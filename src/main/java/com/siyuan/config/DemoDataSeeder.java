package com.siyuan.config;

import com.siyuan.domain.entity.Space;
import com.siyuan.domain.entity.User;
import com.siyuan.domain.enums.Role;
import com.siyuan.repository.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 演示数据初始化器：首次启动时自动写入虚构演示账号与 6 间空间。
 *
 * <p>如果启动命令带了 --reset 参数，会先清空所有业务表再重新写入初始数据，
 * 方便答辩演示前一键恢复干净状态。
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final SpaceRepository spaceRepository;
    private final ReservationRepository reservationRepository;
    private final WaitlistEntryRepository waitlistRepository;
    private final PenaltyRepository penaltyRepository;
    private final ClosureRepository closureRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final SettingRepository settingRepository;

    public DemoDataSeeder(UserRepository userRepository,
                          SpaceRepository spaceRepository,
                          ReservationRepository reservationRepository,
                          WaitlistEntryRepository waitlistRepository,
                          PenaltyRepository penaltyRepository,
                          ClosureRepository closureRepository,
                          NotificationRepository notificationRepository,
                          AuditLogRepository auditLogRepository,
                          SettingRepository settingRepository) {
        this.userRepository = userRepository;
        this.spaceRepository = spaceRepository;
        this.reservationRepository = reservationRepository;
        this.waitlistRepository = waitlistRepository;
        this.penaltyRepository = penaltyRepository;
        this.closureRepository = closureRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.settingRepository = settingRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (args.containsOption("reset")) {
            resetAllData();
            System.out.println("数据库已重置为演示初始状态。");
            return;
        }
        seedIfEmpty();
    }

    /** 清空全部表并重新写入演示数据（注意按外键依赖倒序删除）。 */
    @Transactional
    public void resetAllData() {
        penaltyRepository.deleteAll();
        waitlistRepository.deleteAll();
        reservationRepository.deleteAll();
        closureRepository.deleteAll();
        notificationRepository.deleteAll();
        auditLogRepository.deleteAll();
        settingRepository.deleteAll();
        spaceRepository.deleteAll();
        userRepository.deleteAll();
        seedIfEmpty();
    }

    /** 仅当用户表为空时写入，重复启动不会产生重复数据。 */
    @Transactional
    public void seedIfEmpty() {
        if (userRepository.count() > 0) {
            return;
        }
        userRepository.save(new User("stu1", PasswordUtil.hash("123456"), "学生甲", Role.STUDENT));
        userRepository.save(new User("stu2", PasswordUtil.hash("123456"), "学生乙", Role.STUDENT));
        userRepository.save(new User("stu3", PasswordUtil.hash("123456"), "学生丙", Role.STUDENT));
        userRepository.save(new User("admin", PasswordUtil.hash("admin123"), "管理员丁", Role.ADMIN));

        spaceRepository.save(new Space("研讨室 A", "闵行校区", "主图书馆", "B201", 6, true, true, "100001", "可讨论，请控制音量；离开时关闭投影"));
        spaceRepository.save(new Space("研讨室 B", "闵行校区", "主图书馆", "B202", 8, true, true, "100002", "可讨论，请控制音量；离开时关闭投影"));
        spaceRepository.save(new Space("静音自习室 1", "闵行校区", "主图书馆", "A305", 4, false, false, "100003", "保持安静，禁止讨论和饮食"));
        spaceRepository.save(new Space("小组讨论间", "闵行校区", "东上院", "108", 10, true, true, "100004", "可讨论；白板用后请擦净"));
        spaceRepository.save(new Space("研讨室 C", "徐汇校区", "包玉刚图书馆", "302", 6, false, true, "100005", "可讨论，请控制音量"));
        spaceRepository.save(new Space("静音自习室 2", "徐汇校区", "包玉刚图书馆", "410", 2, false, false, "100006", "保持安静，禁止讨论和饮食"));
    }
}
