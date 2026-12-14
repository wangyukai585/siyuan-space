package com.siyuan.service;

import com.siyuan.config.AppClock;
import com.siyuan.config.BookingProperties;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.repository.ReservationRepository;
import com.siyuan.repository.SpaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 到期清理服务：处理由“时间推进”自动触发的三类业务（UC-10、UC-11、UC-18）。
 *
 * <p>设计取舍（惰性清理 vs 后台轮询）：
 * 在 AppInterceptor 中注册为“每个 HTTP 请求到达控制器前自动执行一次”。
 * 相比后台定时线程，惰性清理具有三大优点：
 *   1. 结果等价：任何用户在看到页面前，到期状态必定已更新到最新；
 *   2. 配合演示时钟：管理员拨快时间后刷新页面立即生效，无需等待调度周期；
 *   3. 幂等安全：每一步仅筛选仍处于旧状态的记录，重复执行结果完全一致。
 */
@Service
public class TaskService {

    private final ReservationRepository reservationRepository;
    private final SpaceRepository spaceRepository;
    private final CreditService creditService;
    private final WaitlistService waitlistService;
    private final CommonHelper helper;
    private final BookingProperties props;
    private final AppClock clock;

    public TaskService(ReservationRepository reservationRepository,
                       SpaceRepository spaceRepository,
                       CreditService creditService,
                       WaitlistService waitlistService,
                       CommonHelper helper,
                       BookingProperties props,
                       AppClock clock) {
        this.reservationRepository = reservationRepository;
        this.spaceRepository = spaceRepository;
        this.creditService = creditService;
        this.waitlistService = waitlistService;
        this.helper = helper;
        this.props = props;
        this.clock = clock;
    }

    /** 依次执行三项到期处理。 */
    @Transactional
    public void runDueTasks() {
        releaseNoShows();
        finishEnded();
        waitlistService.expireDue();
    }

    /**
     * 未签到处理（UC-10）：超过签到截止时间仍为 CONFIRMED 的预约自动释放并记 2 分违约。
     * 条件 startTime < now - 15 分钟 等价于 now > 签到截止时间（严格大于），恰好在截止点签到仍有效。
     */
    private void releaseNoShows() {
        LocalDateTime now = clock.now();
        LocalDateTime deadlinePassed = now.minusMinutes(props.getCheckinAfterMinutes());
        List<Reservation> noShows = reservationRepository
                .findByStatusAndStartTimeBefore(ReservationStatus.CONFIRMED, deadlinePassed);

        for (Reservation r : noShows) {
            spaceRepository.findByIdForUpdate(r.getSpace().getId());
            r.setStatus(ReservationStatus.NO_SHOW);
            r.setCheckoutAt(now);
            reservationRepository.saveAndFlush(r);

            String slot = helper.fmtSlot(r.getStartTime(), r.getEndTime());
            helper.notifyUser(r.getUser().getId(), "预约未签到已被释放：" + r.getSpace().getName() + " " + slot);
            helper.writeLog("系统", "未签到释放", r.getUser().getName() + " " + r.getSpace().getName() + " " + slot);
            creditService.addPenalty(r.getUser(), r, "未签到", props.getNoShowPoints());
            waitlistService.allocate(r.getSpace().getId());
        }
    }

    /** 自动结束（UC-11）：到达结束时间且仍处于 IN_USE 的预约自动改为 COMPLETED。 */
    private void finishEnded() {
        LocalDateTime now = clock.now();
        List<Reservation> ended = reservationRepository
                .findByStatusAndEndTimeLessThanEqual(ReservationStatus.IN_USE, now);
        for (Reservation r : ended) {
            r.setStatus(ReservationStatus.COMPLETED);
            r.setCheckoutAt(r.getEndTime());
            reservationRepository.save(r);
        }
    }
}
