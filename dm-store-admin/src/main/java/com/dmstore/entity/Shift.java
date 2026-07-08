package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@TableName("shift")
public class Shift {
    @TableId(type = IdType.ASSIGN_ID)
    private Long shiftId;
    private Long dmId;
    private Long storeId;
    private LocalDate shiftDate;
    private Integer shiftType;
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalTime actualStart;
    private LocalTime actualEnd;
    private Integer status;
    private Integer basePay;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
