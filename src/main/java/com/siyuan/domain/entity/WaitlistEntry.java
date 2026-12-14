package com.siyuan.domain.entity;

import com.siyuan.domain.enums.WaitlistStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 候补记录实体：目标空间与时段被占用时，学生加入队列等待空出。
 */
@Entity
@Table(name = "waitlist_entries")
public class WaitlistEntry {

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
    @Column(nullable = false, length = 16)
    private WaitlistStatus status = WaitlistStatus.WAITING;

    /** 入队时间，决定先来后到的递补顺序（BR-07）。 */
    @Column(nullable = false)
    private LocalDateTime joinedAt;

    /** 仅 OFFERED（待确认）状态有值：必须在此之前确认，否则失效并顺延给下一位。 */
    private LocalDateTime offerUntil;

    protected WaitlistEntry() {
    }

    public WaitlistEntry(User user, Space space, LocalDateTime startTime, LocalDateTime endTime,
                         int people, LocalDateTime joinedAt) {
        this.user = user;
        this.space = space;
        this.startTime = startTime;
        this.endTime = endTime;
        this.people = people;
        this.status = WaitlistStatus.WAITING;
        this.joinedAt = joinedAt;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Space getSpace() { return space; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public int getPeople() { return people; }
    public WaitlistStatus getStatus() { return status; }
    public void setStatus(WaitlistStatus status) { this.status = status; }
    public LocalDateTime getJoinedAt() { return joinedAt; }
    public LocalDateTime getOfferUntil() { return offerUntil; }
    public void setOfferUntil(LocalDateTime offerUntil) { this.offerUntil = offerUntil; }
}
