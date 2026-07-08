package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SeatGrantRecordResponse {
    private Long grantId;
    private Long memberId;
    private String memberName;
    private String activityName;
    private Integer grantType;
    private Integer grantCount;
    private Integer usedCount;
    private LocalDateTime expiredAt;
    private Integer status;
    private String remark;
    private String grantedByName;
    private LocalDateTime createdAt;
}
