package com.siyuan.domain.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 操作日志实体：只增不改，记录所有关键业务动作，用于事后审计追踪（FR-18）。
 */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 操作者姓名，或自动任务写入的“系统”。 */
    @Column(nullable = false, length = 32)
    private String actor;

    @Column(nullable = false, length = 32)
    private String action;

    @Column(length = 300)
    private String detail = "";

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected AuditLog() {
    }

    public AuditLog(String actor, String action, String detail, LocalDateTime createdAt) {
        this.actor = actor;
        this.action = action;
        this.detail = detail == null ? "" : detail;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getActor() { return actor; }
    public String getAction() { return action; }
    public String getDetail() { return detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
