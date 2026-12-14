package com.siyuan;

import com.siyuan.config.PasswordUtil;
import com.siyuan.domain.entity.User;
import com.siyuan.domain.enums.Role;
import com.siyuan.exception.BizException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 并发防重复预约测试（NFR-02）与 Web 端到端 MockMvc 测试（含权限拦截、登录、查询、预约、管理端与演示时钟）。
 */
@AutoConfigureMockMvc
class ConcurrencyAndWebTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void concurrentBookingAllowsOnlyOneWinnerPerSpace() throws Exception {
        // 准备 10 名不同学生，使用 CountDownLatch 让 10 个线程在同一瞬间抢订研讨室 A 的同一时段
        int threads = 10;
        List<Long> userIds = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            User u = userRepository.save(new User("race_" + i, PasswordUtil.hash("123456"), "并发学生" + i, Role.STUDENT));
            userIds.add(u.getId());
        }

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch startGun = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger rejectedCount = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (Long uid : userIds) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    startGun.await();
                    bookingService.create(uid, roomA.getId(), at(0, 14, 0), at(0, 16, 0), 2);
                    successCount.incrementAndGet();
                } catch (BizException e) {
                    rejectedCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }

        ready.await(5, TimeUnit.SECONDS);
        startGun.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        // 数据库行级悲观写锁保证：10 人同时抢订同一间房，严格只有 1 人成功、9 人被业务拒绝
        assertEquals(1, successCount.get());
        assertEquals(threads - 1, rejectedCount.get());
        assertEquals(1, reservationRepository.findAll().size());
    }

    @Test
    void authGuardsAndStudentWebFlow() throws Exception {
        // 未登录访问首页重定向到登录页
        mockMvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));

        // 错误密码登录失败
        mockMvc.perform(post("/login").param("username", "stu1").param("password", "wrong"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("账号或密码错误")));

        // 学生登录成功
        MockHttpSession stuSession = (MockHttpSession) mockMvc.perform(
                        post("/login").param("username", "stu1").param("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession();

        // 学生越权访问管理端被拦回首页（FR-02）
        mockMvc.perform(get("/admin/spaces").session(stuSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        // 查询空间并提交预约
        String today = BASE_TIME.toLocalDate().toString();
        mockMvc.perform(get("/").session(stuSession)
                        .param("date", today).param("start", "14:00").param("end", "16:00").param("people", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("研讨室 A")));

        mockMvc.perform(post("/reserve").session(stuSession)
                        .param("spaceId", roomA.getId().toString())
                        .param("date", today).param("start", "14:00").param("end", "16:00").param("people", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/me"));

        // 个人中心可见该预约，并支持一键标为已读
        mockMvc.perform(get("/me").session(stuSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("研讨室 A")));
        mockMvc.perform(post("/notifications/read").session(stuSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/me"));

        // 退出登录
        mockMvc.perform(get("/logout").session(stuSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void adminPagesAndDemoClockFlow() throws Exception {
        MockHttpSession adminSession = (MockHttpSession) mockMvc.perform(
                        post("/login").param("username", "admin").param("password", "admin123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/reservations"))
                .andReturn().getRequest().getSession();

        // 管理端 5 个主页面均可正常渲染
        mockMvc.perform(get("/admin/reservations").session(adminSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/spaces").session(adminSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/closures").session(adminSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/penalties").session(adminSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/logs").session(adminSession)).andExpect(status().isOk());

        // 演示时钟拨快与重置
        mockMvc.perform(post("/admin/clock").session(adminSession)
                        .param("action", "advance").param("minutes", "45"))
                .andExpect(status().is3xxRedirection());
        assertEquals(BASE_TIME.plusMinutes(45), clock.now());

        mockMvc.perform(post("/admin/clock").session(adminSession).param("action", "reset"))
                .andExpect(status().is3xxRedirection());
        assertEquals(0L, clock.offsetMinutes());
    }
}
