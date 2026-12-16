package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalTime;

@Data
public class NightTierResponse {
    private Integer tierNo;
    private Integer dayOffset;
    private LocalTime startTime;
    /** 基础金额（元，两位小数字符串） */
    private String amount;
}
