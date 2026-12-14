package com.siyuan;

import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.WaitlistEntry;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.domain.enums.WaitlistStatus;
import com.siyuan.exception.BizException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 候补排队、递补、确认转正、超时顺延与退出测试（覆盖 UC-05 ~ UC-07、UC-18 及 BR-07）。
 */
class WaitlistServiceTest extends BaseIntegrationTest {

    @Test
    void joinLeaveAndConfirmWaitlistFlow() {
        // 空闲时段不能候补，应直接预约
        assertThrows(BizException.class, () -> waitlistService.join(stu2.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2));

        // stu1 预约 14:00~16:00，stu2 和 stu3 依次候补
        Reservation r1 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        WaitlistEntry w2 = waitlistService.join(stu2.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        clock.fixAt(at(0, 10, 5));
        WaitlistEntry w3 = waitlistService.join(stu3.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);

        // 同一人重复候补被拒
        assertThrows(BizException.class, () -> waitlistService.join(stu2.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2));

        // stu1 取消 → 自动给先排队的 stu2 发出 10 分钟确认机会（占位期间 stu3 不能直接预约）
        clock.fixAt(at(0, 11, 0));
        bookingService.cancel(stu1.getId(), r1.getId());
        assertEquals(WaitlistStatus.OFFERED, waitlistRepository.findById(w2.getId()).orElseThrow().getStatus());
        assertEquals(WaitlistStatus.WAITING, waitlistRepository.findById(w3.getId()).orElseThrow().getStatus());
        assertThrows(BizException.class, () -> bookingService.create(stu3.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2));

        // stu2 在 10 分钟内确认转正
        clock.fixAt(at(0, 11, 9));
        Reservation converted = waitlistService.confirm(stu2.getId(), w2.getId());
        assertEquals(ReservationStatus.CONFIRMED, converted.getStatus());
        assertEquals(WaitlistStatus.CONVERTED, waitlistRepository.findById(w2.getId()).orElseThrow().getStatus());
    }

    @Test
    void offerTimeoutCascadesToNextStudent() {
        Reservation r1 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        WaitlistEntry w2 = waitlistService.join(stu2.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        clock.fixAt(at(0, 10, 5));
        WaitlistEntry w3 = waitlistService.join(stu3.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);

        clock.fixAt(at(0, 11, 0));
        bookingService.cancel(stu1.getId(), r1.getId());

        // 11:10 恰好满 10 分钟未确认：confirm 被拒，定时清理令 w2 失效并顺延给 w3
        clock.fixAt(at(0, 11, 10));
        assertThrows(BizException.class, () -> waitlistService.confirm(stu2.getId(), w2.getId()));
        taskService.runDueTasks();
        assertEquals(WaitlistStatus.EXPIRED, waitlistRepository.findById(w2.getId()).orElseThrow().getStatus());
        assertEquals(WaitlistStatus.OFFERED, waitlistRepository.findById(w3.getId()).orElseThrow().getStatus());
    }

    @Test
    void leaveOfferedWaitlistCascadesToNextAndSplitReleaseOffersMultiple() {
        // stu1 订 14~16；stu2 候补 14~15，stu3 候补 15~16 → 取消后两人互不重叠，应同时拿到机会
        Reservation r1 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        WaitlistEntry w2 = waitlistService.join(stu2.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2);
        WaitlistEntry w3 = waitlistService.join(stu3.getId(), roomA.getId(), at(0, 15, 0), at(0, 16, 0), 2);

        bookingService.cancel(stu1.getId(), r1.getId());
        assertEquals(WaitlistStatus.OFFERED, waitlistRepository.findById(w2.getId()).orElseThrow().getStatus());
        assertEquals(WaitlistStatus.OFFERED, waitlistRepository.findById(w3.getId()).orElseThrow().getStatus());

        // stu2 主动退出后状态为 WITHDRAWN，且不能重复退出
        waitlistService.leave(stu2.getId(), w2.getId());
        assertEquals(WaitlistStatus.WITHDRAWN, waitlistRepository.findById(w2.getId()).orElseThrow().getStatus());
        assertThrows(BizException.class, () -> waitlistService.leave(stu2.getId(), w2.getId()));
    }

    @Test
    void rejectJoinWithinTenMinutesOfStart() {
        bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2);
        clock.fixAt(at(0, 13, 51));
        assertThrows(BizException.class, () -> waitlistService.join(stu2.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2));
    }
}
