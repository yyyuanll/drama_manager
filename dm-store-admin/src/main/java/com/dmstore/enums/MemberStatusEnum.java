package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum MemberStatusEnum {
    ACTIVE(1, "正常"),
    FROZEN(2, "冻结");

    private final int code;
    private final String name;

    MemberStatusEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
