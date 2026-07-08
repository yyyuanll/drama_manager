package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("seat_grant_record")
public class SeatGrantRecord {
    @TableId(type = IdType.ASSIGN_ID)
    private Long grantId;
    private Long memberId;
    private Long storeId;
    private Long activityId;
    private Integer grantType;
    private Integer grantCount;
    private Integer usedCount;
    private LocalDateTime expiredAt;
    private Integer status;
    private String remark;
    private Long grantedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
