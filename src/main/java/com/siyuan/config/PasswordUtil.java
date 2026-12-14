package com.siyuan.config;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 密码加盐哈希工具（PBKDF2-HMAC-SHA256）。
 *
 * <p>为什么不引入整套 Spring Security？
 * 本项目只需要“密码哈希 + 会话登录 + 学生/管理员两级权限”，
 * 直接用 JDK 自带的 PBKDF2 做密码存储、配合一个 50 行的拦截器做权限控制，
 * 既保证数据库不存明文密码（NFR-04），又避免引入几十个默认过滤器链导致答辩难以讲清。
 */
public final class PasswordUtil {

    private static final int ITERATIONS = 10_000;
    private static final int KEY_LENGTH = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** 生成带随机盐的密码哈希，格式为 "base64(salt):base64(hash)"。 */
    public static String hash(String rawPassword) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] derived = pbkdf2(rawPassword, salt);
        return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(derived);
    }

    /** 校验明文密码是否与存储的加盐哈希匹配（常量时间比对，防时序攻击）。 */
    public static boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null || !storedHash.contains(":")) {
            return false;
        }
        String[] parts = storedHash.split(":", 2);
        byte[] salt = Base64.getDecoder().decode(parts[0]);
        byte[] expected = Base64.getDecoder().decode(parts[1]);
        byte[] actual = pbkdf2(rawPassword, salt);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] pbkdf2(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("密码哈希计算失败", e);
        }
    }
}
