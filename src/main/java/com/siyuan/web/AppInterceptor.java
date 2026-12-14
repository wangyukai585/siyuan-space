package com.siyuan.web;

import com.siyuan.domain.entity.User;
import com.siyuan.repository.UserRepository;
import com.siyuan.service.TaskService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * 全局请求前置拦截器。
 *
 * <p>在每个控制器方法执行之前统一做三件事（横切关注点集中管理）：
 *   1. 执行惰性到期清理 TaskService.runDueTasks()，确保页面看到的状态始终最新；
 *   2. 从 HttpSession 读取 userId 并加载当前 User 放入请求属性；
 *   3. 统一拦截未登录请求与越权访问管理端的请求（FR-02），避免每个接口重复写判断。
 */
@Component
public class AppInterceptor implements HandlerInterceptor {

    public static final String SESSION_USER_ID = "userId";
    public static final String ATTR_USER = "currentUser";

    private final TaskService taskService;
    private final UserRepository userRepository;

    public AppInterceptor(TaskService taskService, UserRepository userRepository) {
        this.taskService = taskService;
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 1. 惰性清理到期任务
        taskService.runDueTasks();

        // 2. 加载当前登录用户
        HttpSession session = request.getSession(false);
        User user = null;
        if (session != null && session.getAttribute(SESSION_USER_ID) instanceof Long userId) {
            user = userRepository.findById(userId).orElse(null);
        }
        request.setAttribute(ATTR_USER, user);

        // 3. 登录与角色权限校验
        String uri = request.getRequestURI();
        if (uri.equals("/login") || uri.equals("/logout") || uri.startsWith("/error")) {
            return true;
        }
        if (user == null) {
            response.sendRedirect("/login");
            return false;
        }
        if (uri.startsWith("/admin") && !user.isAdmin()) {
            FlashMap flashMap = RequestContextUtils.getOutputFlashMap(request);
            flashMap.put("flashError", "没有权限访问管理页面");
            var manager = RequestContextUtils.getFlashMapManager(request);
            if (manager != null) {
                manager.saveOutputFlashMap(flashMap, request, response);
            }
            response.sendRedirect("/");
            return false;
        }
        return true;
    }
}
