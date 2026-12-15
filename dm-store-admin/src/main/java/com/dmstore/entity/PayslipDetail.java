package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("payslip_detail")
public class PayslipDetail {
    @TableId(type = IdType.ASSIGN_ID)
    private Long detailId;
    private Long payslipId;
    private Long scheduleId;
    private Integer detailType;
    private Integer amount;
    private Long assignmentId;
    private Long scriptId;
    private Long characterId;
    private String characterNameSnapshot;
    private Integer roleTypeSnapshot;
    private String scriptNameSnapshot;
    private LocalDateTime startsAtSnapshot;
    private LocalDateTime endsAtSnapshot;
    private LocalDateTime actualEndAtSnapshot;
    private String roomNameSnapshot;
    private Integer nightTierSnapshot;
    private Integer nightPoolSnapshot;
    private Integer recipientCountSnapshot;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
