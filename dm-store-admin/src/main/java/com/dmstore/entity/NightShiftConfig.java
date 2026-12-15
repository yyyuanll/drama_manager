package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@TableName("night_shift_config")
public class NightShiftConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long configId;
    private Long storeId;
    private Long scriptId;
    private LocalTime tier1Start;
    private LocalTime tier1End;
    private Integer tier1Amount;
    private LocalTime tier2Start;
    private LocalTime tier2End;
    private Integer tier2Amount;
    private LocalTime tier3Start;
    private LocalTime tier3End;
    private Integer tier3Amount;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
