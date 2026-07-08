package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("member")
public class Member {
    @TableId(type = IdType.ASSIGN_ID)
    private Long memberId;
    private Long storeId;
    private String name;
    private String phone;
    private Integer level;
    private Integer balance;
    private Integer totalRecharge;
    private Integer totalSpent;
    private Integer totalGameCount;
    private Integer seatLockCount;
    private Integer status;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
