package com.siyuan.service;

import com.siyuan.config.AppClock;
import com.siyuan.config.BookingProperties;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.User;
import com.siyuan.domain.entity.WaitlistEntry;
import com.siyuan.domain.enums.WaitlistStatus;
import com.siyuan.exception.BizException;
import com.siyuan.repository.ReservationRepository;
import com.siyuan.repository.SpaceRepository;
import com.siyuan.repository.UserRepository;
import com.siyuan.repository.WaitlistEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 候补服务：加入候补、退出候补、确认候补机会、候补递补算法与超时处理。
 *
 * <p>对应用例 UC-05 ~ UC-07，以及系统自动触发的候补递补与候补超时（UC-18）。
 */
@Service
public class WaitlistService {

    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final WaitlistEntryRepository waitlistRepository;
    private final ReservationRepository reservationRepository;
    private final RuleChecker ruleChecker;
    private final CommonHelper helper;
    private final BookingProperties props;
    private final AppClock clock;

    public WaitlistService(SpaceRepository spaceRepository,
                           UserRepository userRepository,
                           WaitlistEntryRepository waitlistRepository,
                           ReservationRepository reservationRepository,
                           RuleChecker ruleChecker,
                           CommonHelper helper,
                           BookingProperties props,
                           AppClock clock) {
        this.spaceRepository = spaceRepository;
        this.userRepository = userRepository;
        this.waitlistRepository = waitlistRepository;
        this.reservationRepository = reservationRepository;
        this.ruleChecker = ruleChecker;
        this.helper = helper;
        this.props = props;
        this.clock = clock;
    }

    /** 学生加入候补（UC-05）。 */
    @Transactional
    public WaitlistEntry join(Long userId, Long spaceId, LocalDateTime start, LocalDateTime end, int people) {
        LocalDateTime now = clock.now();
        // 对目标空间加悲观写锁，防止在判断“房间被占用”瞬间房间刚好被释放
        Space space = spaceRepository.findByIdForUpdate(spaceId)
                .filter(s -> !s.isDeleted() && s.isActive())
                .orElseThrow(() -> new BizException("该空间不存在或已停用"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException("用户不存在"));

        ruleChecker.validateSlot(space, start, end, people, now);
        if (user.isSuspended(now)) {
            throw new BizException("预约资格已暂停至 " + user.getSuspendedUntil().format(CommonHelper.FMT_MD_HM) + "，暂不能候补");
        }
        // 距开始不足 10 分钟不收候补：即使立刻空出，也无法给满 10 分钟确认期
        if (Duration.between(now, start).toMinutes() < props.getOfferMinutes()) {
            throw new BizException("距开始不足 10 分钟，不能再加入候补");
        }
        if (ruleChecker.findClosure(spaceId, start, end).isPresent()) {
            throw new BizException("该时段空间临时停用，不能候补");
        }
        if (!ruleChecker.roomIsOccupied(spaceId, start, end)) {
            throw new BizException("该时段目前空闲，请直接预约");
        }
        if (ruleChecker.userHasConflict(userId, start, end)) {
            throw new BizException("你在该时段已有预约或候补");
        }

        WaitlistEntry entry = waitlistRepository.save(new WaitlistEntry(user, space, start, end, people, now));
        helper.writeLog(user.getName(), "加入候补", space.getName() + " " + helper.fmtSlot(start, end));
        return entry;
    }

    /** 学生主动退出候补（UC-06）。 */
    @Transactional
    public void leave(Long userId, Long entryId) {
        WaitlistEntry entry = getOwnEntry(userId, entryId);
        // 锁定对应空间，保证退出 OFFERED 占位并递补下一位时无并发空档
        spaceRepository.findByIdForUpdate(entry.getSpace().getId());

        if (!entry.getStatus().isPending()) {
            throw new BizException("该候补" + entry.getStatus().getLabel() + "，无需退出");
        }
        boolean wasOffered = entry.getStatus() == WaitlistStatus.OFFERED;
        entry.setStatus(WaitlistStatus.WITHDRAWN);
        waitlistRepository.saveAndFlush(entry);
        helper.writeLog(entry.getUser().getName(), "退出候补",
                entry.getSpace().getName() + " " + helper.fmtSlot(entry.getStartTime(), entry.getEndTime()));

        // 若退出前正占着房间，立刻把机会顺延给下一位排队者
        if (wasOffered) {
            allocate(entry.getSpace().getId());
        }
    }

    /** 学生确认候补机会，候补转为正式预约（UC-07）。 */
    @Transactional
    public Reservation confirm(Long userId, Long entryId) {
        LocalDateTime now = clock.now();
        WaitlistEntry entry = getOwnEntry(userId, entryId);
        Space space = spaceRepository.findByIdForUpdate(entry.getSpace().getId())
                .orElseThrow(() -> new BizException("空间不存在"));
        User user = entry.getUser();

        if (entry.getStatus() != WaitlistStatus.OFFERED) {
            throw new BizException("该候补当前没有可确认的机会");
        }
        // 严格早于截止时间：即使惰性清理尚未执行，此处也以精确时间为准拦截过期机会
        if (!now.isBefore(entry.getOfferUntil()) || !now.isBefore(entry.getStartTime())) {
            throw new BizException("候补机会已过期");
        }
        if (user.isSuspended(now)) {
            throw new BizException("预约资格已暂停，无法确认");
        }
        if (ruleChecker.quotaIsFull(user.getId(), now)) {
            throw new BizException("有效预约已达 " + props.getMaxActiveReservations() + " 个上限，无法确认");
        }
        // 检查本人冲突时忽略当前候补记录自己
        if (ruleChecker.userHasConflict(user.getId(), entry.getStartTime(), entry.getEndTime(), entry.getId())) {
            throw new BizException("你在该时段已有其他预约或候补");
        }

        // 在同一事务内将 OFFERED 占位直接转为正式预约，中间不存在空档被他人抢走
        Reservation reservation = reservationRepository.save(
                new Reservation(user, space, entry.getStartTime(), entry.getEndTime(), entry.getPeople(), now));
        entry.setStatus(WaitlistStatus.CONVERTED);
        waitlistRepository.save(entry);

        String slot = helper.fmtSlot(entry.getStartTime(), entry.getEndTime());
        helper.notifyUser(user.getId(), "候补转正成功：" + space.getName() + " " + slot);
        helper.writeLog(user.getName(), "确认候补", space.getName() + " " + slot);
        return reservation;
    }

    /**
     * 候补递补算法（在调用方的事务与空间悲观锁内执行）。
     *
     * <p>为什么与释放房间放在同一个事务里？
     * 释放与递补原子提交，普通预约无法在间隙插队抢走本应给候补者的房间。
     *
     * <p>算法逻辑（按 joinedAt、id 从早到晚遍历排队者）：
     *   - 时段已开始或资格不满足 → 标为已失效；
     *   - 距开始不足 10 分钟 → 来不及给完整确认期，跳过；
     *   - 目标时段仍被停用或占用 → 暂时满足不了，保留排队位置继续看下一位；
     *   - 完全空闲 → 发出 10 分钟确认机会并立刻 flush，使循环内后续候补能感知该占位。
     */
    public void allocate(Long spaceId) {
        LocalDateTime now = clock.now();
        List<WaitlistEntry> queue = waitlistRepository
                .findBySpaceIdAndStatusOrderByJoinedAtAscIdAsc(spaceId, WaitlistStatus.WAITING);

        for (WaitlistEntry entry : queue) {
            if (!entry.getStartTime().isAfter(now)) {
                expireEntry(entry, "时段已开始");
                continue;
            }
            User user = entry.getUser();
            if (user.isSuspended(now)
                    || ruleChecker.quotaIsFull(user.getId(), now)
                    || ruleChecker.userHasConflict(user.getId(), entry.getStartTime(), entry.getEndTime(), entry.getId())) {
                expireEntry(entry, "预约资格不满足（暂停、配额已满或时间冲突）");
                continue;
            }
            if (Duration.between(now, entry.getStartTime()).toMinutes() < props.getOfferMinutes()) {
                continue;
            }
            if (ruleChecker.findClosure(spaceId, entry.getStartTime(), entry.getEndTime()).isPresent()) {
                continue;
            }
            if (ruleChecker.roomIsOccupied(spaceId, entry.getStartTime(), entry.getEndTime())) {
                continue;
            }

            entry.setStatus(WaitlistStatus.OFFERED);
            entry.setOfferUntil(now.plusMinutes(props.getOfferMinutes()));
            // flush 到数据库，保证同一循环里后面的候补检查 roomIsOccupied 时能看到这条新占位
            waitlistRepository.saveAndFlush(entry);

            String slot = helper.fmtSlot(entry.getStartTime(), entry.getEndTime());
            helper.notifyUser(user.getId(),
                    "候补有机会了：" + entry.getSpace().getName() + " " + slot
                            + "，请在 " + entry.getOfferUntil().format(CommonHelper.FMT_HM) + " 前到个人中心确认");
            helper.writeLog("系统", "发出候补机会", user.getName() + " " + entry.getSpace().getName());
        }
    }

    /** 处理到期候补（由 TaskService 在请求前惰性调用）：超时的 OFFERED 失效并顺延，已开始的 WAITING 失效。 */
    public void expireDue() {
        LocalDateTime now = clock.now();
        List<WaitlistEntry> timedOut = waitlistRepository
                .findByStatusAndOfferUntilLessThanEqual(WaitlistStatus.OFFERED, now);
        Set<Long> freedSpaceIds = new HashSet<>();
        for (WaitlistEntry entry : timedOut) {
            expireEntry(entry, "超时未确认");
            freedSpaceIds.add(entry.getSpace().getId());
        }
        waitlistRepository.flush();
        for (Long spaceId : freedSpaceIds) {
            spaceRepository.findByIdForUpdate(spaceId);
            allocate(spaceId);
        }

        List<WaitlistEntry> started = waitlistRepository
                .findByStatusAndStartTimeLessThanEqual(WaitlistStatus.WAITING, now);
        for (WaitlistEntry entry : started) {
            expireEntry(entry, "时段已开始");
        }
    }

    private void expireEntry(WaitlistEntry entry, String reason) {
        entry.setStatus(WaitlistStatus.EXPIRED);
        waitlistRepository.save(entry);
        helper.notifyUser(entry.getUser().getId(),
                "候补已失效（" + reason + "）：" + entry.getSpace().getName() + " "
                        + helper.fmtSlot(entry.getStartTime(), entry.getEndTime()));
    }

    /** 按编号查询候补并校验归属当前用户，防止越权操作（FR-02）。 */
    private WaitlistEntry getOwnEntry(Long userId, Long entryId) {
        WaitlistEntry entry = waitlistRepository.findById(entryId).orElse(null);
        if (entry == null || !entry.getUser().getId().equals(userId)) {
            throw new BizException("候补记录不存在");
        }
        return entry;
    }
}
