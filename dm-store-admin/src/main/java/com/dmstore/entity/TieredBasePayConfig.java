package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 阶梯式底薪配置：按每月出场次数分档，每档 {最少场次, 底薪金额(分)}。
 * 一门店多条档位，按 min_sessions 升序。
 */
@Data
@TableName("tiered_base_pay_config")
public class TieredBasePayConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long configId;
    private Long storeId;
    /** 该档所需的最少出场场次（含） */
    private Integer minSessions;
    /** 该档底薪金额（分） */
    private Integer basePayCents;
    private Integer sortOrder;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
