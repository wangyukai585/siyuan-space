package com.siyuan;

import com.siyuan.domain.entity.Closure;
import com.siyuan.domain.entity.Penalty;
import com.siyuan.domain.entity.Reservation;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.WaitlistEntry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 完整 Web 控制器端到端测试：覆盖学生端与管理端所有表单提交、错误处理与页面渲染。
 */
@AutoConfigureMockMvc
class WebControllerFlowTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private MockHttpSession loginAs(String username, String password) throws Exception {
        return (MockHttpSession) mockMvc.perform(
                        post("/login").param("username", username).param("password", password))
                .andExpect(status().is3xxRedirection())
                .andReturn().getRequest().getSession();
    }

    @Test
    void studentFullWebLifecycle() throws Exception {
        MockHttpSession s1 = loginAs("stu1", "123456");
        MockHttpSession s2 = loginAs("stu2", "123456");
        String today = BASE_TIME.toLocalDate().toString();

        // 1. 预约失败（人数非法）跳回查询页带错误提示
        mockMvc.perform(post("/reserve").session(s1)
                        .param("spaceId", roomA.getId().toString())
                        .param("date", today).param("start", "14:00").param("end", "16:00").param("people", "99"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("flashError"));

        // 2. stu1 预约 14:00~16:00，stu2 加入候补
        mockMvc.perform(post("/reserve").session(s1)
                        .param("spaceId", roomA.getId().toString())
                        .param("date", today).param("start", "14:00").param("end", "16:00").param("people", "2"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/me"));

        mockMvc.perform(post("/waitlist/join").session(s2)
                        .param("spaceId", roomA.getId().toString())
                        .param("date", today).param("start", "14:00").param("end", "16:00").param("people", "2"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/me"));

        // 3. stu1 取消预约 → stu2 拿到候补机会 → stu2 确认转正
        Reservation r1 = reservationRepository.findByUserIdOrderByStartTimeDesc(stu1.getId()).getFirst();
        mockMvc.perform(post("/reservations/" + r1.getId() + "/cancel").session(s1))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));

        WaitlistEntry w2 = waitlistRepository.findTop10ByUserIdOrderByJoinedAtDesc(stu2.getId()).getFirst();
        mockMvc.perform(post("/waitlist/" + w2.getId() + "/confirm").session(s2))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));

        // 4. 拨快到 14:00，stu2 签到（先输错码、再输对码）并提前签退
        Reservation r2 = reservationRepository.findByUserIdOrderByStartTimeDesc(stu2.getId()).getFirst();
        clock.fixAt(at(0, 14, 0));
        mockMvc.perform(post("/reservations/" + r2.getId() + "/checkin").session(s2).param("code", "000000"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashError"));
        mockMvc.perform(post("/reservations/" + r2.getId() + "/checkin").session(s2).param("code", "100001"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));
        mockMvc.perform(post("/reservations/" + r2.getId() + "/checkout").session(s2))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));

        // 5. 候补退出流程
        bookingService.create(stu1.getId(), roomB.getId(), at(0, 16, 0), at(0, 17, 0), 2);
        WaitlistEntry wLeave = waitlistService.join(stu2.getId(), roomB.getId(), at(0, 16, 0), at(0, 17, 0), 2);
        mockMvc.perform(post("/waitlist/" + wLeave.getId() + "/leave").session(s2))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));
    }

    @Test
    void adminFullWebLifecycle() throws Exception {
        MockHttpSession adminSession = loginAs("admin", "admin123");
        String today = BASE_TIME.toLocalDate().toString();

        // 管理员访问首页自动跳转到管理端预约总览
        mockMvc.perform(get("/").session(adminSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/reservations"));

        // 1. 空间新增、编辑视图、修改、停用、删除
        mockMvc.perform(post("/admin/spaces/save").session(adminSession)
                        .param("name", "临时测试室").param("campus", "闵行校区")
                        .param("building", "东下院").param("roomNo", "301")
                        .param("capacity", "6").param("openTime", "08:00").param("closeTime", "22:00")
                        .param("hasProjector", "on").param("allowDiscussion", "on").param("rules", "测试"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));

        Space created = spaceRepository.findByDeletedFalseOrderByNameAsc().stream()
                .filter(s -> s.getName().equals("临时测试室")).findFirst().orElseThrow();

        mockMvc.perform(get("/admin/spaces").session(adminSession).param("edit", created.getId().toString()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("修改空间：临时测试室")));

        mockMvc.perform(post("/admin/spaces/" + created.getId() + "/toggle").session(adminSession))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));
        mockMvc.perform(post("/admin/spaces/" + created.getId() + "/delete").session(adminSession))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));

        // 非法容量提示错误
        mockMvc.perform(post("/admin/spaces/save").session(adminSession)
                        .param("name", "坏数据").param("campus", "闵行").param("building", "A").param("roomNo", "1")
                        .param("capacity", "abc"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashError"));

        // 2. 临时停用：预览影响 → 确认停用 → 解除停用
        bookingService.create(stu1.getId(), roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
        mockMvc.perform(post("/admin/closures/add").session(adminSession)
                        .param("spaceId", roomA.getId().toString()).param("date", today)
                        .param("start", "13:00").param("end", "17:00")
                        .param("reason", "电路检修").param("step", "preview"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("确认后将取消以下")));

        mockMvc.perform(post("/admin/closures/add").session(adminSession)
                        .param("spaceId", roomA.getId().toString()).param("date", today)
                        .param("start", "13:00").param("end", "17:00")
                        .param("reason", "电路检修").param("step", "confirm"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));

        Closure c = closureRepository.findAll().getFirst();
        mockMvc.perform(post("/admin/closures/" + c.getId() + "/delete").session(adminSession))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));

        // 3. 违约记录撤销页面与接口
        Reservation rLate = bookingService.create(stu1.getId(), roomB.getId(), at(0, 11, 0), at(0, 12, 0), 2);
        bookingService.cancel(stu1.getId(), rLate.getId()); // 距开始仅 1 小时，记 1 分
        Penalty p = penaltyRepository.findAll().getFirst();
        mockMvc.perform(post("/admin/penalties/" + p.getId() + "/revoke").session(adminSession)
                        .param("note", "确认属误操作"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashSuccess"));
        assertEquals(0, creditService.currentPoints(stu1.getId()));

        // 4. 操作日志与演示时钟异常参数校验
        mockMvc.perform(get("/admin/logs").session(adminSession))
                .andExpect(status().isOk()).andExpect(content().string(containsString("撤销违约")));
        mockMvc.perform(post("/admin/clock").session(adminSession)
                        .param("action", "advance").param("minutes", "-5"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("flashError"));
    }
}
