package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 剧本修仙特殊日期覆盖（一行一档，组合主键 store_id + script_id + open_date + tier_no）。
 * 不存在行即沿用该档基础价；0 元覆盖必须保留行。物理删除，走自定义 Mapper SQL。
 */
@Data
@TableName("script_night_override")
public class ScriptNightOverride {
    private Long storeId;
    private Long scriptId;
    private LocalDate openDate;
    private Integer tierNo;
    private Integer amountCents;
    private LocalDateTime updatedAt;
}
