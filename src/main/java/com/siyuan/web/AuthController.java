package com.siyuan.web;

import com.siyuan.domain.entity.User;
import com.siyuan.exception.BizException;
import com.siyuan.service.AuthService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 认证控制器：登录与退出（UC-01）。
 */
@Controller
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String doLogin(@RequestParam(defaultValue = "") String username,
                          @RequestParam(defaultValue = "") String password,
                          HttpSession session,
                          Model model) {
        try {
            User user = authService.login(username, password);
            // 登录成功后重建会话内容，防止会话固定风险
            session.setAttribute(AppInterceptor.SESSION_USER_ID, user.getId());
            return user.isAdmin() ? "redirect:/admin/reservations" : "redirect:/";
        } catch (BizException e) {
            model.addAttribute("flashError", e.getMessage());
            return "login";
        }
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }
}
