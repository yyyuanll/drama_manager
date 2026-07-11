package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("seat_lock_history")
public class SeatLockHistory {
    @TableId(type = IdType.ASSIGN_ID)
    private Long historyId;
    private Long memberId;
    private Long storeId;
    private Integer oldCount;
    private Integer newCount;
    private Integer delta;
    private Long operatorId;
    private LocalDateTime createdAt;
}
