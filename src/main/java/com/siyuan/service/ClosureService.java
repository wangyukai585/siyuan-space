package com.siyuan.service;

import com.siyuan.config.AppClock;
import com.siyuan.domain.entity.Closure;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.User;
import com.siyuan.domain.entity.WaitlistEntry;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.domain.enums.WaitlistStatus;
import com.siyuan.exception.BizException;
import com.siyuan.repository.ClosureRepository;
import com.siyuan.repository.ReservationRepository;
import com.siyuan.repository.SpaceRepository;
import com.siyuan.repository.WaitlistEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 临时停用服务：影响预览、设置临时停用、解除停用（UC-13）。
 */
@Service
public class ClosureService {

    private final SpaceRepository spaceRepository;
    private final ClosureRepository closureRepository;
    private final ReservationRepository reservationRepository;
    private final WaitlistEntryRepository waitlistRepository;
    private final CommonHelper helper;
    private final AppClock clock;

    public ClosureService(SpaceRepository spaceRepository,
                          ClosureRepository closureRepository,
                          ReservationRepository reservationRepository,
                          WaitlistEntryRepository waitlistRepository,
                          CommonHelper helper,
                          AppClock clock) {
        this.spaceRepository = spaceRepository;
        this.closureRepository = closureRepository;
        this.reservationRepository = reservationRepository;
        this.waitlistRepository = waitlistRepository;
        this.helper = helper;
        this.clock = clock;
    }

    /** 停用影响预览：只读查询该时段内会被取消的有效预约，供管理员确认前核对。 */
    public List<Reservation> preview(Long spaceId, LocalDateTime start, LocalDateTime end) {
        return reservationRepository.findSpaceOverlaps(spaceId, ReservationStatus.ACTIVE, start, end);
    }

    /**
     * 设置临时停用，返回被取消的预约数。
     *
     * <p>在悲观锁与同一事务内完成三件事（FR-16）：
     *   1. 写入停用记录；
     *   2. 取消所有相交的有效预约（不记学生违约分）；
     *   3. 令所有相交的未结束候补失效并通知学生。
     */
    @Transactional
    public int create(User admin, Long spaceId, LocalDateTime start, LocalDateTime end, String reason) {
        LocalDateTime now = clock.now();
        Space space = spaceRepository.findByIdForUpdate(spaceId)
                .filter(s -> !s.isDeleted())
                .orElseThrow(() -> new BizException("空间不存在"));
        if (!start.isBefore(end)) {
            throw new BizException("结束时间必须晚于开始时间");
        }
        if (!end.isAfter(now)) {
            throw new BizException("停用时段已经过去");
        }
        String trimmedReason = reason == null ? "" : reason.trim();
        if (trimmedReason.isEmpty()) {
            throw new BizException("请填写停用原因");
        }

        closureRepository.save(new Closure(space, start, end, trimmedReason, admin.getName(), now));

        // 在锁内重新查询受影响预约，防止预览到确认之间又有新预约进来
        List<Reservation> affected = preview(spaceId, start, end);
        for (Reservation r : affected) {
            r.setStatus(ReservationStatus.ADMIN_CANCELLED);
            r.setCheckoutAt(now);
            reservationRepository.save(r);
            helper.notifyUser(r.getUser().getId(),
                    "因空间临时停用（" + trimmedReason + "），你的预约 " + space.getName() + " "
                            + helper.fmtSlot(r.getStartTime(), r.getEndTime()) + " 已被取消，不计违约，请重新预约其他空间");
        }

        List<WaitlistEntry> entries = waitlistRepository
                .findSpaceOverlaps(spaceId, WaitlistStatus.PENDING, start, end);
        for (WaitlistEntry entry : entries) {
            entry.setStatus(WaitlistStatus.EXPIRED);
            waitlistRepository.save(entry);
            helper.notifyUser(entry.getUser().getId(),
                    "因空间临时停用，你的候补 " + space.getName() + " "
                            + helper.fmtSlot(entry.getStartTime(), entry.getEndTime()) + " 已失效");
        }

        helper.writeLog(admin.getName(), "设置临时停用",
                space.getName() + " " + helper.fmtSlot(start, end) + "，原因：" + trimmedReason
                        + "，取消预约 " + affected.size() + " 个，失效候补 " + entries.size() + " 个");
        return affected.size();
    }

    /** 解除停用：仅恢复可预约性，之前被取消的预约不自动恢复。 */
    @Transactional
    public void remove(User admin, Long closureId) {
        Closure closure = closureRepository.findById(closureId)
                .orElseThrow(() -> new BizException("停用记录不存在"));
        helper.writeLog(admin.getName(), "解除临时停用",
                closure.getSpace().getName() + " " + helper.fmtSlot(closure.getStartTime(), closure.getEndTime()));
        closureRepository.delete(closure);
    }
}
