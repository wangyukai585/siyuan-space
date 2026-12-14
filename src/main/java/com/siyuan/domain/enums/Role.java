package com.siyuan.domain.enums;

/**
 * 用户角色枚举：学生或管理员。
 */
public enum Role {
    STUDENT("学生"),
    ADMIN("管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
