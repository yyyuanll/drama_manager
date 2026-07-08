package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("seat_lock_record")
public class SeatLockRecord {
    @TableId(type = IdType.ASSIGN_ID)
    private Long lockId;
    private Long memberId;
    private Long storeId;
    private Long scheduleId;
    private Integer lockType;
    private Integer lockCount;
    private LocalDateTime lockedAt;
    private LocalDateTime expireAt;
    private LocalDateTime releasedAt;
    private Integer status;
    private String remark;
    private Long lockedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
