package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("night_shift_override")
public class NightShiftOverride {
    @TableId(type = IdType.ASSIGN_ID)
    private Long overrideId;
    private Long storeId;
    private Long scriptId;
    private LocalDate overrideDate;
    private Integer overrideType;
    private Integer tier1Amount;
    private Integer tier2Amount;
    private Integer tier3Amount;
    private String description;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
