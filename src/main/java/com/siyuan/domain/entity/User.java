package com.siyuan.domain.entity;

import com.siyuan.domain.enums.Role;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 用户实体：学生或管理员。
 *
 * <p>表名显式指定为 users，因为 user 在 PostgreSQL 等数据库中是保留关键字。
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String username;

    /** 只存加盐哈希后的密码摘要，不存明文（见 PasswordUtil）。 */
    @Column(nullable = false, length = 256)
    private String passwordHash;

    @Column(nullable = false, length = 32)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role = Role.STUDENT;

    /** 预约资格暂停截止时间；为空表示未被暂停。 */
    private LocalDateTime suspendedUntil;

    protected User() {
    }

    public User(String username, String passwordHash, String name, Role role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.name = name;
        this.role = role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /**
     * 判断当前是否处于暂停期。
     *
     * <p>采用“实时判断”设计：只要当前时间过了 suspendedUntil 就自动恢复，
     * 不需要后台定时任务去写数据库（对应“恢复预约资格”规则 BR-08）。
     */
    public boolean isSuspended(LocalDateTime now) {
        return suspendedUntil != null && now.isBefore(suspendedUntil);
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getName() { return name; }
    public Role getRole() { return role; }
    public LocalDateTime getSuspendedUntil() { return suspendedUntil; }
    public void setSuspendedUntil(LocalDateTime suspendedUntil) { this.suspendedUntil = suspendedUntil; }
}
