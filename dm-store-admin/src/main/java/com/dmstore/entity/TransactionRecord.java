package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("transaction_record")
public class TransactionRecord {
    @TableId(type = IdType.ASSIGN_ID)
    private Long recordId;
    private Long memberId;
    private Long storeId;
    private Integer transType;
    private Integer amount;
    private Integer balanceBefore;
    private Integer balanceAfter;
    private Integer paymentMethod;
    private Integer bizType;
    private Long bizId;
    private String remark;
    private Long operatorId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
