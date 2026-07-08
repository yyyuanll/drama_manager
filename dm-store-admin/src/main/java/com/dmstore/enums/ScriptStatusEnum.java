package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum ScriptStatusEnum {
    ACTIVE(1, "正常"),
    DISABLED(2, "停用");

    private final int code;
    private final String name;

    ScriptStatusEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
