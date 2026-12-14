package com.siyuan.domain.entity;

import com.siyuan.domain.enums.ReservationStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 预约实体：某名学生在左闭右开时段 [startTime, endTime) 内独占一间学习空间。
 */
@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "space_id", nullable = false)
    private Space space;

    @Column(nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private LocalDateTime endTime;

    @Column(nullable = false)
    private int people;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.CONFIRMED;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime checkinAt;

    private LocalDateTime checkoutAt;

    protected Reservation() {
    }

    public Reservation(User user, Space space, LocalDateTime startTime, LocalDateTime endTime,
                       int people, LocalDateTime createdAt) {
        this.user = user;
        this.space = space;
        this.startTime = startTime;
        this.endTime = endTime;
        this.people = people;
        this.status = ReservationStatus.CONFIRMED;
        this.createdAt = createdAt;
    }

    /** 签到窗口起点：开始前 beforeMinutes 分钟（默认 10 分钟，BR-06）。 */
    public LocalDateTime checkinOpen(int beforeMinutes) {
        return startTime.minusMinutes(beforeMinutes);
    }

    /** 签到窗口终点：开始后 afterMinutes 分钟（默认 15 分钟，BR-06）。 */
    public LocalDateTime checkinDeadline(int afterMinutes) {
        return startTime.plusMinutes(afterMinutes);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Space getSpace() { return space; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public int getPeople() { return people; }
    public ReservationStatus getStatus() { return status; }
    public void setStatus(ReservationStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getCheckinAt() { return checkinAt; }
    public void setCheckinAt(LocalDateTime checkinAt) { this.checkinAt = checkinAt; }
    public LocalDateTime getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(LocalDateTime checkoutAt) { this.checkoutAt = checkoutAt; }
}
