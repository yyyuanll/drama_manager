package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 剧本修仙档位（一行一档，组合主键 store_id + script_id + tier_no）。
 * 采用物理删除，不使用 MyBatis-Plus 逻辑删除；所有读写走 ScriptNightTierMapper 自定义 SQL。
 */
@Data
@TableName("script_night_tier")
public class ScriptNightTier {
    private Long storeId;
    private Long scriptId;
    private Integer tierNo;
    private Integer dayOffset;
    private LocalTime startTime;
    private Integer amountCents;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
