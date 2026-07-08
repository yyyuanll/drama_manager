package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum SeatBizTypeEnum {
    RECHARGE(1, "充值"),
    GAME_CONSUME(2, "打本消费"),
    GOODS(3, "购买商品"),
    OTHER(4, "其他");

    private final int code;
    private final String name;

    SeatBizTypeEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
