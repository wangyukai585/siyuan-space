package com.siyuan.domain.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 临时停用实体：管理员因维修、考试等原因，将某间空间在指定时段设为不可预约（UC-13）。
 */
@Entity
@Table(name = "closures")
public class Closure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "space_id", nullable = false)
    private Space space;

    @Column(nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private LocalDateTime endTime;

    @Column(nullable = false, length = 200)
    private String reason;

    @Column(nullable = false, length = 32)
    private String createdBy;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected Closure() {
    }

    public Closure(Space space, LocalDateTime startTime, LocalDateTime endTime,
                   String reason, String createdBy, LocalDateTime createdAt) {
        this.space = space;
        this.startTime = startTime;
        this.endTime = endTime;
        this.reason = reason;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Space getSpace() { return space; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public String getReason() { return reason; }
    public String getCreatedBy() { return createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
