package com.siyuan.service;

import com.siyuan.config.AppClock;
import com.siyuan.config.BookingProperties;
import com.siyuan.domain.entity.Penalty;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.User;
import com.siyuan.domain.entity.WaitlistEntry;
import com.siyuan.domain.enums.WaitlistStatus;
import com.siyuan.exception.BizException;
import com.siyuan.repository.PenaltyRepository;
import com.siyuan.repository.UserRepository;
import com.siyuan.repository.WaitlistEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 信用服务：违约记分、资格暂停、管理员撤销误记。
 *
 * <p>对应需求 FR-15 与用例 UC-14。规则 BR-08：最近 30 天滚动累计达到 4 分暂停预约资格 7 天。
 */
@Service
public class CreditService {

    private final PenaltyRepository penaltyRepository;
    private final UserRepository userRepository;
    private final WaitlistEntryRepository waitlistRepository;
    private final WaitlistService waitlistService;
    private final CommonHelper helper;
    private final BookingProperties props;
    private final AppClock clock;

    public CreditService(PenaltyRepository penaltyRepository,
                         UserRepository userRepository,
                         WaitlistEntryRepository waitlistRepository,
                         WaitlistService waitlistService,
                         CommonHelper helper,
                         BookingProperties props,
                         AppClock clock) {
        this.penaltyRepository = penaltyRepository;
        this.userRepository = userRepository;
        this.waitlistRepository = waitlistRepository;
        this.waitlistService = waitlistService;
        this.helper = helper;
        this.props = props;
        this.clock = clock;
    }

    /** 计算学生当前违约分：最近 30 天内、未被撤销的违约记录分数之和。 */
    public int currentPoints(Long userId) {
        LocalDateTime since = clock.now().minusDays(props.getPenaltyWindowDays());
        return penaltyRepository.findByUserIdAndRevokedFalseAndCreatedAtAfter(userId, since)
                .stream()
                .mapToInt(Penalty::getPoints)
                .sum();
    }

    /**
     * 记一次违约（在取消预约或未签到处理的事务内调用）。
     * 若累计分达到阈值且尚未处于暂停期，立即暂停预约资格 7 天，并令其未结束候补失效。
     */
    public void addPenalty(User user, Reservation reservation, String reason, int points) {
        LocalDateTime now = clock.now();
        penaltyRepository.saveAndFlush(new Penalty(user, reservation, reason, points, now));
        helper.notifyUser(user.getId(), "因" + reason + "记违约 " + points + " 分");

        int total = currentPoints(user.getId());
        // 已在暂停期内不重复暂停、不叠加延长（边界规则 C-04）
        if (total >= props.getSuspendThreshold() && !user.isSuspended(now)) {
            user.setSuspendedUntil(now.plusDays(props.getSuspendDays()));
            userRepository.saveAndFlush(user);
            helper.notifyUser(user.getId(),
                    "近 30 天违约分累计 " + total + " 分，预约资格暂停至 "
                            + user.getSuspendedUntil().format(CommonHelper.FMT_MD_HM) + "（已有预约不受影响）");
            helper.writeLog("系统", "暂停资格", user.getName() + " 累计 " + total + " 分");
            invalidateWaitlist(user);
        }
    }

    /** 管理员撤销一条误记的违约（UC-14）：保留记录只打标记，重算分数后若低于阈值则立即恢复资格。 */
    @Transactional
    public void revokePenalty(User admin, Long penaltyId, String note) {
        Penalty penalty = penaltyRepository.findById(penaltyId)
                .orElseThrow(() -> new BizException("违约记录不存在"));
        if (penalty.isRevoked()) {
            throw new BizException("该记录已撤销，无需重复操作");
        }
        String trimmedNote = note == null ? "" : note.trim();
        if (trimmedNote.isEmpty()) {
            throw new BizException("请填写撤销依据（如故障说明）");
        }

        penalty.setRevoked(true);
        penalty.setRevokeNote(trimmedNote);
        penaltyRepository.saveAndFlush(penalty);

        User user = penalty.getUser();
        int total = currentPoints(user.getId());
        if (user.isSuspended(clock.now()) && total < props.getSuspendThreshold()) {
            user.setSuspendedUntil(null);
            userRepository.save(user);
            helper.notifyUser(user.getId(), "违约记录已撤销，预约资格已恢复");
        }
        helper.notifyUser(user.getId(),
                "管理员撤销了你的一条违约记录（" + penalty.getReason() + " " + penalty.getPoints() + " 分）");
        helper.writeLog(admin.getName(), "撤销违约",
                user.getName() + " " + penalty.getReason() + "，依据：" + trimmedNote);
    }

    /** 暂停资格后令其所有未结束候补失效；若释放了 OFFERED 占位，立刻递补给其他人。 */
    private void invalidateWaitlist(User user) {
        List<WaitlistEntry> entries = waitlistRepository.findByUserIdAndStatusIn(user.getId(), WaitlistStatus.PENDING);
        Set<Long> freedSpaceIds = new HashSet<>();
        for (WaitlistEntry entry : entries) {
            if (entry.getStatus() == WaitlistStatus.OFFERED) {
                freedSpaceIds.add(entry.getSpace().getId());
            }
            entry.setStatus(WaitlistStatus.EXPIRED);
            waitlistRepository.save(entry);
        }
        waitlistRepository.flush();
        for (Long spaceId : freedSpaceIds) {
            waitlistService.allocate(spaceId);
        }
    }
}
