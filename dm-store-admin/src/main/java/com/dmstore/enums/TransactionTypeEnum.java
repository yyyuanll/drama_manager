package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum TransactionTypeEnum {
    RECHARGE(1, "充值"),
    CONSUME(2, "消费"),
    REFUND(3, "退款"),
    RECHARGE_BONUS(4, "充值赠送"),
    SEAT_DEDUCTION(5, "席次抵扣"),
    CONSUME_BONUS_DEDUCTION(6, "消费赠送金扣减");

    private final int code;
    private final String name;

    TransactionTypeEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
