package com.siyuan.domain.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 违约记录实体：迟取消记 1 分，未签到记 2 分（BR-05 / BR-06 / BR-08）。
 *
 * <p>管理员撤销误记时不物理删除，只置 revoked=true 并填写 revokeNote，保持可追溯。
 */
@Entity
@Table(name = "penalties")
public class Penalty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @Column(nullable = false, length = 32)
    private String reason;

    @Column(nullable = false)
    private int points;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(length = 200)
    private String revokeNote = "";

    protected Penalty() {
    }

    public Penalty(User user, Reservation reservation, String reason, int points, LocalDateTime createdAt) {
        this.user = user;
        this.reservation = reservation;
        this.reason = reason;
        this.points = points;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Reservation getReservation() { return reservation; }
    public String getReason() { return reason; }
    public int getPoints() { return points; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isRevoked() { return revoked; }
    public void setRevoked(boolean revoked) { this.revoked = revoked; }
    public String getRevokeNote() { return revokeNote; }
    public void setRevokeNote(String revokeNote) { this.revokeNote = revokeNote; }
}
