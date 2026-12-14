package com.siyuan.domain.enums;

/**
 * 学生查询空间时，每间房在目标时段呈现的三种状态。
 */
public enum SpaceState {
    FREE("可预约"),
    WAITLIST("可候补"),
    UNAVAILABLE("不可用");

    private final String label;

    SpaceState(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
