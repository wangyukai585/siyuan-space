package com.siyuan;

import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.exception.BizException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 预约、取消、签到、签退核心规则测试（覆盖 UC-03、UC-04、UC-08、UC-09 及 BR-01~BR-06）。
 */
class BookingServiceTest extends BaseIntegrationTest {

    @Test
    void createReservationSuccessAndAdjacentSlotsAllowed() {
        // [14:00, 15:00) 与 [15:00, 16:00) 左闭右开不重叠（BR-04）
        Reservation r1 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2);
        Reservation r2 = bookingService.create(stu2.getId(), roomA.getId(), at(0, 15, 0), at(0, 16, 0), 3);
        assertEquals(ReservationStatus.CONFIRMED, r1.getStatus());
        assertEquals(ReservationStatus.CONFIRMED, r2.getStatus());
    }

    @Test
    void rejectInvalidTimeGranularityDurationAdvanceAndPast() {
        // 非整点/半点
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 15), at(0, 15, 0), 2));
        // 跨天
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 21, 0), at(1, 9, 0), 2));
        // 时长不足 30 分钟
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 14, 0), 2));
        // 超过 4 小时
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 18, 30), 2));
        // 过去时间
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 9, 30), at(0, 10, 30), 2));
        // 提前超过 7 天
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(7, 10, 0), at(7, 11, 0), 2));
    }

    @Test
    void rejectCapacityAndOpenHoursViolation() {
        // 人数 <= 0 或超过容量
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 0));
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 7));
        // 超出开放时间 08:00~22:00
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(1, 7, 30), at(1, 8, 30), 2));
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(1, 21, 30), at(1, 22, 30), 2));
    }

    @Test
    void rejectQuotaLimitUserConflictAndRoomOverlap() {
        bookingService.create(stu1.getId(), roomA.getId(), at(0, 11, 0), at(0, 12, 0), 2);
        // 本人同一时段不能订另一间房
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomB.getId(), at(0, 11, 30), at(0, 12, 30), 2));
        // 他人不能订相交时段
        assertThrows(BizException.class, () -> bookingService.create(stu2.getId(), roomA.getId(), at(0, 11, 30), at(0, 12, 30), 2));

        // 配额上限 3 个
        bookingService.create(stu1.getId(), roomA.getId(), at(0, 13, 0), at(0, 14, 0), 2);
        bookingService.create(stu1.getId(), roomA.getId(), at(0, 15, 0), at(0, 16, 0), 2);
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(0, 17, 0), at(0, 18, 0), 2));
    }

    @Test
    void cancelFreeAtExactlyTwoHoursAndLateUnderTwoHours() {
        // 14:00 开始：12:00 恰好提前 2 小时，免费取消
        Reservation r1 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2);
        clock.fixAt(at(0, 12, 0));
        assertEquals(0, bookingService.cancel(stu1.getId(), r1.getId()));
        assertEquals(0, creditService.currentPoints(stu1.getId()));

        // 16:00 开始：14:00:01 取消（不足 2 小时），记 1 分
        Reservation r2 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 16, 0), at(0, 17, 0), 2);
        clock.fixAt(at(0, 14, 0).plusSeconds(1));
        assertEquals(1, bookingService.cancel(stu1.getId(), r2.getId()));
        assertEquals(1, creditService.currentPoints(stu1.getId()));
    }

    @Test
    void cancelGuardsOwnershipAndStartedReservation() {
        Reservation r = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2);
        // 别人不能取消我的预约
        assertThrows(BizException.class, () -> bookingService.cancel(stu2.getId(), r.getId()));
        // 已开始不能取消
        clock.fixAt(at(0, 14, 0));
        assertThrows(BizException.class, () -> bookingService.cancel(stu1.getId(), r.getId()));
    }

    @Test
    void checkInWindowBoundariesCodeAndCheckOut() {
        Reservation r = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);

        // 13:49 早于窗口起点（13:50）
        clock.fixAt(at(0, 13, 49));
        assertThrows(BizException.class, () -> bookingService.checkIn(stu1.getId(), r.getId(), "100001"));

        // 13:50 恰好到达起点，但签到码错误
        clock.fixAt(at(0, 13, 50));
        assertThrows(BizException.class, () -> bookingService.checkIn(stu1.getId(), r.getId(), "999999"));

        // 14:15 恰好到达截止点（闭区间右端点），签到成功
        clock.fixAt(at(0, 14, 15));
        bookingService.checkIn(stu1.getId(), r.getId(), "100001");
        assertEquals(ReservationStatus.IN_USE, reservationRepository.findById(r.getId()).orElseThrow().getStatus());

        // 重复签到拒绝
        assertThrows(BizException.class, () -> bookingService.checkIn(stu1.getId(), r.getId(), "100001"));
        // 使用中不能取消，只能签退
        assertThrows(BizException.class, () -> bookingService.cancel(stu1.getId(), r.getId()));

        // 提前签退
        clock.fixAt(at(0, 14, 45));
        bookingService.checkOut(stu1.getId(), r.getId());
        assertEquals(ReservationStatus.COMPLETED, reservationRepository.findById(r.getId()).orElseThrow().getStatus());
        // 重复签退拒绝
        assertThrows(BizException.class, () -> bookingService.checkOut(stu1.getId(), r.getId()));
    }

    @Test
    void checkInAfterDeadlineRejected() {
        Reservation r = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2);
        clock.fixAt(at(0, 14, 15).plusSeconds(1));
        assertThrows(BizException.class, () -> bookingService.checkIn(stu1.getId(), r.getId(), "100001"));
    }
}
