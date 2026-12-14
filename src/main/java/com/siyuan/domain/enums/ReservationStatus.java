package com.siyuan.domain.enums;

import java.util.List;

/**
 * 预约状态枚举。
 *
 * <p>使用强类型枚举而不是裸字符串，编译期就能防止拼写错误；
 * 同时为每个枚举值维护中文 label，页面显示与《软件需求规约》完全一致。
 *
 * <p>预约状态流转：
 * <pre>
 *   CONFIRMED（已确认） ──签到──▶ IN_USE（使用中） ──签退/到点──▶ COMPLETED（已完成）
 *       ├── 学生取消 ──▶ CANCELLED（已取消）
 *       ├── 临时停用 ──▶ ADMIN_CANCELLED（管理员取消）
 *       └── 超时未签 ──▶ NO_SHOW（未签到释放）
 * </pre>
 */
public enum ReservationStatus {
    CONFIRMED("已确认"),
    IN_USE("使用中"),
    COMPLETED("已完成"),
    CANCELLED("已取消"),
    ADMIN_CANCELLED("管理员取消"),
    NO_SHOW("未签到释放");

    /** “有效预约”集合：正在占用房间的两种状态。判断空闲与配额时只看这两种。 */
    public static final List<ReservationStatus> ACTIVE = List.of(CONFIRMED, IN_USE);

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isActive() {
        return this == CONFIRMED || this == IN_USE;
    }
}
