package com.dmstore.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class MemberResponse {
    private Long memberId;
    private String name;
    private String phone;
    private Integer level;
    private BigDecimal balance;
    private BigDecimal totalRecharge;
    private BigDecimal totalSpent;
    private Integer totalGameCount;
    private Integer seatLockCount;
    private Integer status;
    private String remark;
    private LocalDateTime createdAt;
}
