package com.siyuan;

import com.siyuan.domain.entity.Closure;
import com.siyuan.domain.entity.Penalty;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.WaitlistEntry;
import com.siyuan.domain.enums.ReservationStatus;
import com.siyuan.domain.enums.SpaceState;
import com.siyuan.domain.enums.WaitlistStatus;
import com.siyuan.exception.BizException;
import com.siyuan.service.SpaceService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 违约暂停与撤销、临时停用、空间维护与条件查询、到期自动任务测试。
 * 覆盖 UC-02、UC-10、UC-11、UC-12、UC-13、UC-14 及 BR-08。
 */
class CreditClosureSpaceTest extends BaseIntegrationTest {

    @Test
    void noShowReleasesRoomAddsTwoPointsAndSuspendsAtFourPoints() {
        // 第 1 次未签到：记 2 分
        Reservation r1 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 11, 0), at(0, 12, 0), 2);
        // 第 2 次未签到：记 2 分 → 累计 4 分触发 7 天暂停
        Reservation r2 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 13, 0), at(0, 14, 0), 2);
        // 同时让 stu2 占了 roomB，stu1 候补 roomB，验证暂停后 stu1 的候补自动失效
        bookingService.create(stu2.getId(), roomB.getId(), at(0, 16, 0), at(0, 17, 0), 2);
        WaitlistEntry w1 = waitlistService.join(stu1.getId(), roomB.getId(), at(0, 16, 0), at(0, 17, 0), 2);

        // 拨快到 13:16，两次都超过签到截止（11:15 和 13:15）
        clock.fixAt(at(0, 13, 16));
        taskService.runDueTasks();

        assertEquals(ReservationStatus.NO_SHOW, reservationRepository.findById(r1.getId()).orElseThrow().getStatus());
        assertEquals(ReservationStatus.NO_SHOW, reservationRepository.findById(r2.getId()).orElseThrow().getStatus());
        assertEquals(4, creditService.currentPoints(stu1.getId()));
        assertTrue(userRepository.findById(stu1.getId()).orElseThrow().isSuspended(clock.now()));
        assertEquals(WaitlistStatus.EXPIRED, waitlistRepository.findById(w1.getId()).orElseThrow().getStatus());

        // 暂停期内禁止新建预约
        assertThrows(BizException.class, () -> bookingService.create(stu1.getId(), roomA.getId(), at(1, 10, 0), at(1, 11, 0), 2));

        // 管理员撤销其中一条违约（依据不能为空）→ 降为 2 分，立即恢复预约资格
        Penalty p1 = penaltyRepository.findByUserIdOrderByCreatedAtDesc(stu1.getId()).getFirst();
        assertThrows(BizException.class, () -> creditService.revokePenalty(admin, p1.getId(), "   "));
        creditService.revokePenalty(admin, p1.getId(), "网络故障导致无法签到");
        assertThrows(BizException.class, () -> creditService.revokePenalty(admin, p1.getId(), "重复撤销"));

        assertEquals(2, creditService.currentPoints(stu1.getId()));
        assertFalse(userRepository.findById(stu1.getId()).orElseThrow().isSuspended(clock.now()));
    }

    @Test
    void rollingThirtyDayWindowAndAutoComplete() {
        Reservation r = bookingService.create(stu1.getId(), roomA.getId(), at(0, 11, 0), at(0, 12, 0), 2);
        // 签到并到点自动结束（UC-11）
        clock.fixAt(at(0, 11, 0));
        bookingService.checkIn(stu1.getId(), r.getId(), "100001");
        clock.fixAt(at(0, 12, 0));
        taskService.runDueTasks();
        assertEquals(ReservationStatus.COMPLETED, reservationRepository.findById(r.getId()).orElseThrow().getStatus());

        // 迟取消记 1 分；31 天后自动滚出窗口归 0
        Reservation r2 = bookingService.create(stu1.getId(), roomA.getId(), at(0, 13, 0), at(0, 14, 0), 2);
        clock.fixAt(at(0, 12, 30));
        bookingService.cancel(stu1.getId(), r2.getId());
        assertEquals(1, creditService.currentPoints(stu1.getId()));

        clock.fixAt(at(31, 12, 30));
        assertEquals(0, creditService.currentPoints(stu1.getId()));
    }

    @Test
    void closurePreviewCreateAndRemove() {
        Reservation r = bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        WaitlistEntry w = waitlistService.join(stu2.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);

        // 预览返回 1 个受影响预约
        assertEquals(1, closureService.preview(roomA.getId(), at(0, 13, 0), at(0, 17, 0)).size());

        // 原因不能为空
        assertThrows(BizException.class, () -> closureService.create(admin, roomA.getId(), at(0, 13, 0), at(0, 17, 0), ""));

        // 设置临时停用：取消预约（不扣分）+ 候补失效
        int cancelled = closureService.create(admin, roomA.getId(), at(0, 13, 0), at(0, 17, 0), "投影仪维修");
        assertEquals(1, cancelled);
        assertEquals(ReservationStatus.ADMIN_CANCELLED, reservationRepository.findById(r.getId()).orElseThrow().getStatus());
        assertEquals(0, creditService.currentPoints(stu1.getId()));
        assertEquals(WaitlistStatus.EXPIRED, waitlistRepository.findById(w.getId()).orElseThrow().getStatus());

        // 停用期间查询显示“不可用”，且不能预约或候补
        var found = spaceService.search(at(0, 14, 0), at(0, 15, 0), 2, "闵行校区", true, true);
        var roomAResult = found.stream().filter(x -> x.space().getId().equals(roomA.getId())).findFirst().orElseThrow();
        assertEquals(SpaceState.UNAVAILABLE, roomAResult.state());
        assertThrows(BizException.class, () -> bookingService.create(stu3.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2));

        // 解除停用后恢复可预约
        Closure c = closureRepository.findAll().getFirst();
        closureService.remove(admin, c.getId());
        assertNotNull(bookingService.create(stu3.getId(), roomA.getId(), at(0, 14, 0), at(0, 15, 0), 2));
    }

    @Test
    void spaceCrudAndActiveReservationProtection() {
        // 新增空间
        Space created = spaceService.save(admin,
                new SpaceService.SpaceForm("创新研讨室", "闵行校区", "东中院", "201", 6, "08:00", "22:00", true, true, "测试规则"),
                null);
        assertEquals(6, created.getCheckinCode().length());

        // 预约后不能缩小容量低于预约人数、不能直接停用或删除
        bookingService.create(stu1.getId(), created.getId(), at(0, 14, 0), at(0, 15, 0), 5);
        assertThrows(BizException.class, () -> spaceService.save(admin,
                new SpaceService.SpaceForm("创新研讨室", "闵行校区", "东中院", "201", 4, "08:00", "22:00", true, true, ""),
                created.getId()));
        assertThrows(BizException.class, () -> spaceService.toggleActive(admin, created.getId()));
        assertThrows(BizException.class, () -> spaceService.delete(admin, created.getId()));

        // 通过临时停用清掉预约后，即可长期停用并逻辑删除
        closureService.create(admin, created.getId(), at(0, 13, 0), at(0, 16, 0), "改造");
        spaceService.toggleActive(admin, created.getId());
        assertFalse(spaceRepository.findById(created.getId()).orElseThrow().isActive());
        spaceService.delete(admin, created.getId());
        assertTrue(spaceRepository.findById(created.getId()).orElseThrow().isDeleted());
    }

    @Test
    void searchReturnsThreeStatesCorrectly() {
        // roomA 被占（可候补），roomB 空闲（可预约），静音室过滤掉
        bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        List<SpaceService.SpaceSearchResult> results = spaceService.search(
                at(0, 14, 0), at(0, 15, 0), 2, "闵行校区", true, true);

        var a = results.stream().filter(x -> x.space().getId().equals(roomA.getId())).findFirst().orElseThrow();
        var b = results.stream().filter(x -> x.space().getId().equals(roomB.getId())).findFirst().orElseThrow();
        assertEquals(SpaceState.WAITLIST, a.state());
        assertEquals(SpaceState.FREE, b.state());
    }
}
