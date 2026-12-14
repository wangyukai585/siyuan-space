package com.siyuan.service;

import com.siyuan.config.PasswordUtil;
import com.siyuan.domain.entity.User;
import com.siyuan.exception.BizException;
import com.siyuan.repository.UserRepository;
import org.springframework.stereotype.Service;

/**
 * 认证服务：校验登录账号与密码（UC-01）。
 */
@Service
public class AuthService {

    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * 校验用户名和密码，通过返回 User，否则抛 BizException。
     * 无论“账号不存在”还是“密码错误”都返回相同提示，防止枚举有效账号。
     */
    public User login(String username, String password) {
        String trimmed = username == null ? "" : username.trim();
        User user = userRepository.findByUsername(trimmed)
                .orElseThrow(() -> new BizException("账号或密码错误"));
        if (!PasswordUtil.matches(password, user.getPasswordHash())) {
            throw new BizException("账号或密码错误");
        }
        return user;
    }
}
