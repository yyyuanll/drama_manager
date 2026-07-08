package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("script")
public class Script {
    @TableId(type = IdType.ASSIGN_ID)
    private Long scriptId;
    private Long storeId;
    private String name;
    private Integer type;
    private Integer difficulty;
    private BigDecimal durationHours;
    private Integer playerMin;
    private Integer playerMax;
    private Integer leadCount;
    private Integer supportCount;
    private Integer cameoCount;
    private Integer leadPay;
    private Integer supportPay;
    private Integer cameoPay;
    private Integer purchaseCost;
    private Boolean isExclusive;
    private String coverUrl;
    private String publisher;
    private String author;
    private String description;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
