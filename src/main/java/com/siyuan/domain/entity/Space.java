package com.siyuan.domain.entity;

import jakarta.persistence.*;

/**
 * 学习空间实体：一间可整体预约的自习室或研讨室。
 *
 * <p>同时也是并发控制的锁粒度单元：预约、取消、候补确认等写操作会通过
 * SpaceRepository.findByIdForUpdate 对该空间加数据库行级悲观锁，
 * 保证同一间房的并发请求串行化，而不同房间互不阻塞。
 */
@Entity
@Table(name = "spaces")
public class Space {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String name;

    @Column(nullable = false, length = 32)
    private String campus;

    @Column(nullable = false, length = 64)
    private String building;

    @Column(nullable = false, length = 32)
    private String roomNo;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private boolean hasProjector;

    @Column(nullable = false)
    private boolean allowDiscussion;

    /** 每天开放时间，格式 HH:MM（如 08:00）。 */
    @Column(nullable = false, length = 5)
    private String openTime = "08:00";

    /** 每天关闭时间，格式 HH:MM（如 22:00）。 */
    @Column(nullable = false, length = 5)
    private String closeTime = "22:00";

    @Column(length = 200)
    private String rules = "";

    /** 贴在房间门口的 6 位签到码，学生到场后输入以证明本人到场（UC-08）。 */
    @Column(nullable = false, length = 16)
    private String checkinCode;

    /** false 表示长期停用，学生查询不到。 */
    @Column(nullable = false)
    private boolean active = true;

    /** 逻辑删除标记：只打标记不物理删除，保证历史预约仍可显示房间名。 */
    @Column(nullable = false)
    private boolean deleted = false;

    public Space() {
    }

    public Space(String name, String campus, String building, String roomNo,
                 int capacity, boolean hasProjector, boolean allowDiscussion,
                 String checkinCode, String rules) {
        this.name = name;
        this.campus = campus;
        this.building = building;
        this.roomNo = roomNo;
        this.capacity = capacity;
        this.hasProjector = hasProjector;
        this.allowDiscussion = allowDiscussion;
        this.checkinCode = checkinCode;
        this.rules = rules == null ? "" : rules;
    }

    /** 拼接完整位置，供页面直接展示。 */
    public String getLocation() {
        return campus + " " + building + " " + roomNo;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCampus() { return campus; }
    public void setCampus(String campus) { this.campus = campus; }
    public String getBuilding() { return building; }
    public void setBuilding(String building) { this.building = building; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public boolean isHasProjector() { return hasProjector; }
    public void setHasProjector(boolean hasProjector) { this.hasProjector = hasProjector; }
    public boolean isAllowDiscussion() { return allowDiscussion; }
    public void setAllowDiscussion(boolean allowDiscussion) { this.allowDiscussion = allowDiscussion; }
    public String getOpenTime() { return openTime; }
    public void setOpenTime(String openTime) { this.openTime = openTime; }
    public String getCloseTime() { return closeTime; }
    public void setCloseTime(String closeTime) { this.closeTime = closeTime; }
    public String getRules() { return rules; }
    public void setRules(String rules) { this.rules = rules; }
    public String getCheckinCode() { return checkinCode; }
    public void setCheckinCode(String checkinCode) { this.checkinCode = checkinCode; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
}
