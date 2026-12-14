package com.siyuan;

import com.siyuan.config.AppClock;
import com.siyuan.config.DemoDataSeeder;
import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.User;
import com.siyuan.repository.*;
import com.siyuan.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;

/**
 * 集成测试基类：每个测试用例运行前重置数据库并固定系统时钟，保证用例之间完全独立。
 */
@SpringBootTest
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    /** 固定基准时间：2026-12-10 10:00:00 */
    protected static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 10, 10, 0);

    @Autowired protected AppClock clock;
    @Autowired protected DemoDataSeeder seeder;
    @Autowired protected UserRepository userRepository;
    @Autowired protected SpaceRepository spaceRepository;
    @Autowired protected ReservationRepository reservationRepository;
    @Autowired protected WaitlistEntryRepository waitlistRepository;
    @Autowired protected PenaltyRepository penaltyRepository;
    @Autowired protected ClosureRepository closureRepository;
    @Autowired protected NotificationRepository notificationRepository;
    @Autowired protected AuditLogRepository auditLogRepository;

    @Autowired protected AuthService authService;
    @Autowired protected SpaceService spaceService;
    @Autowired protected BookingService bookingService;
    @Autowired protected WaitlistService waitlistService;
    @Autowired protected CreditService creditService;
    @Autowired protected ClosureService closureService;
    @Autowired protected TaskService taskService;

    protected User stu1, stu2, stu3, admin;
    protected Space roomA, roomB, quietRoom;

    @BeforeEach
    void setUpBase() {
        clock.fixAt(BASE_TIME);
        seeder.resetAllData();
        stu1 = userRepository.findByUsername("stu1").orElseThrow();
        stu2 = userRepository.findByUsername("stu2").orElseThrow();
        stu3 = userRepository.findByUsername("stu3").orElseThrow();
        admin = userRepository.findByUsername("admin").orElseThrow();
        roomA = spaceRepository.findByDeletedFalseOrderByNameAsc().stream()
                .filter(s -> s.getName().equals("研讨室 A")).findFirst().orElseThrow();
        roomB = spaceRepository.findByDeletedFalseOrderByNameAsc().stream()
                .filter(s -> s.getName().equals("研讨室 B")).findFirst().orElseThrow();
        quietRoom = spaceRepository.findByDeletedFalseOrderByNameAsc().stream()
                .filter(s -> s.getName().equals("静音自习室 1")).findFirst().orElseThrow();
    }

    @AfterEach
    void tearDownBase() {
        clock.unfix();
    }

    /** 构造基准日期偏移 days 天、hour:minute 的时间点，简化测试代码。 */
    protected LocalDateTime at(int plusDays, int hour, int minute) {
        return BASE_TIME.toLocalDate().plusDays(plusDays).atTime(hour, minute);
    }
}
