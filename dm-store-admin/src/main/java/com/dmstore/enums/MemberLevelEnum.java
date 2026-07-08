package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum MemberLevelEnum {
    NORMAL(1, "普通会员"),
    SILVER(2, "白银会员"),
    GOLD(3, "黄金会员"),
    DIAMOND(4, "钻石会员");

    private final int code;
    private final String name;

    MemberLevelEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
