package com.siyuan.web;

import com.siyuan.config.AppClock;
import com.siyuan.config.BookingProperties;
import com.siyuan.domain.entity.User;
import com.siyuan.repository.NotificationRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 全局视图模型增强器：为所有 Thymeleaf 模板注入公共变量（当前用户、系统时间、时钟偏移、未读通知数）。
 */
@ControllerAdvice
public class GlobalModelAdvice {

    private static final List<String> TIME_OPTIONS = buildTimeOptions();

    private final AppClock clock;
    private final NotificationRepository notificationRepository;
    private final BookingProperties bookingProperties;

    public GlobalModelAdvice(AppClock clock,
                             NotificationRepository notificationRepository,
                             BookingProperties bookingProperties) {
        this.clock = clock;
        this.notificationRepository = notificationRepository;
        this.bookingProperties = bookingProperties;
    }

    @ModelAttribute("currentUser")
    public User currentUser(HttpServletRequest request) {
        return (User) request.getAttribute(AppInterceptor.ATTR_USER);
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }

    @ModelAttribute("bookingProps")
    public BookingProperties bookingProps() {
        return bookingProperties;
    }

    @ModelAttribute("now")
    public LocalDateTime now() {
        return clock.now();
    }

    @ModelAttribute("clockOffset")
    public long clockOffset() {
        return clock.offsetMinutes();
    }

    @ModelAttribute("unreadCount")
    public long unreadCount(HttpServletRequest request) {
        User user = (User) request.getAttribute(AppInterceptor.ATTR_USER);
        return user == null ? 0L : notificationRepository.countByUserIdAndReadFalse(user.getId());
    }

    @ModelAttribute("timeOptions")
    public List<String> timeOptions() {
        return TIME_OPTIONS;
    }

    /** 生成 08:00、08:30 ... 22:00 的半小时时间下拉选项。 */
    private static List<String> buildTimeOptions() {
        List<String> list = new ArrayList<>();
        for (int h = 8; h <= 22; h++) {
            list.add(String.format("%02d:00", h));
            if (h < 22) {
                list.add(String.format("%02d:30", h));
            }
        }
        return List.copyOf(list);
    }
}
