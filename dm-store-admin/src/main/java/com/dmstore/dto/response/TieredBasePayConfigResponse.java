package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TieredBasePayConfigResponse {
    private Long configId;
    private Long storeId;
    private Integer minSessions;
    /** 底薪金额（元，字符串） */
    private String basePay;
    private Integer sortOrder;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
