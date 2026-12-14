package com.siyuan.service;

import com.siyuan.config.AppClock;
import com.siyuan.domain.entity.AuditLog;
import com.siyuan.domain.entity.Notification;
import com.siyuan.repository.AuditLogRepository;
import com.siyuan.repository.NotificationRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 公共业务辅助组件：发站内通知、写操作日志、统一格式化时段。
 *
 * <p>通知和日志都在调用方的 @Transactional 事务内写入，
 * 保证与主业务（如预约、取消、记违约）同成功、同回滚。
 */
@Component
public class CommonHelper {

    public static final DateTimeFormatter FMT_MD_HM = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    public static final DateTimeFormatter FMT_HM = DateTimeFormatter.ofPattern("HH:mm");

    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final AppClock clock;

    public CommonHelper(NotificationRepository notificationRepository,
                        AuditLogRepository auditLogRepository,
                        AppClock clock) {
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    /** 给指定用户发一条站内通知（跟随当前事务一起提交）。 */
    public void notifyUser(Long userId, String content) {
        notificationRepository.save(new Notification(userId, content, clock.now()));
    }

    /** 写一条操作日志。actor 为操作者姓名，系统自动任务传“系统”。 */
    public void writeLog(String actor, String action, String detail) {
        auditLogRepository.save(new AuditLog(actor, action, detail, clock.now()));
    }

    /** 把时段格式化成“12-11 14:00~16:00”，通知与日志统一使用该格式。 */
    public String fmtSlot(LocalDateTime start, LocalDateTime end) {
        return start.format(FMT_MD_HM) + "~" + end.format(FMT_HM);
    }
}
