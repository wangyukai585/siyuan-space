package com.siyuan.domain.enums;

import java.util.List;

/**
 * 候补状态枚举。
 *
 * <p>候补状态流转：
 * <pre>
 *   WAITING（排队中） ──房间空出且轮到──▶ OFFERED（待确认，占房 10 分钟） ──确认──▶ CONVERTED（已转正）
 *       ├── 主动退出 ──▶ WITHDRAWN（已退出）        └── 超时/失效 ──▶ EXPIRED（已失效，顺延下一位）
 *       └── 停用/暂停/到点 ──▶ EXPIRED（已失效）
 * </pre>
 */
public enum WaitlistStatus {
    WAITING("排队中"),
    OFFERED("待确认"),
    CONVERTED("已转正"),
    WITHDRAWN("已退出"),
    EXPIRED("已失效");

    /** 尚未结束的候补（排队中或待确认）。 */
    public static final List<WaitlistStatus> PENDING = List.of(WAITING, OFFERED);

    private final String label;

    WaitlistStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isPending() {
        return this == WAITING || this == OFFERED;
    }
}
