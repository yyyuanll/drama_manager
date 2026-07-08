package com.dmstore.enums;

import lombok.Getter;

@Getter
public enum ExpenseTypeEnum {
    RENT(1, "房租"),
    UTILITIES(2, "水电"),
    SALARY(3, "工资"),
    SCRIPT_PURCHASE(4, "剧本采购"),
    SUPPLIES(5, "物料"),
    MAINTENANCE(6, "维修"),
    TEAM_BUILDING(7, "团建"),
    OTHER(8, "其他");

    private final int code;
    private final String name;

    ExpenseTypeEnum(int code, String name) {
        this.code = code;
        this.name = name;
    }
}
