package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum ScriptTypeEnum {
    REASONING(1, "推理"),
    EMOTION(2, "情感"),
    HORROR(3, "恐怖"),
    MECHANISM(4, "机制"),
    FUN(5, "欢乐"),
    FACTION(6, "阵营"),
    RESTORATION(7, "还原"),
    MESSAGE(8, "立意"),
    OTHER(9, "其他");

    private final int code;
    private final String name;

    ScriptTypeEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
