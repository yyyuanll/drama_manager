package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class NightShiftConfigResponse {

    private Long configId;
    private Long storeId;
    private Long scriptId;
    private LocalTime tier1Start;
    private LocalTime tier1End;
    private String tier1Amount;
    private LocalTime tier2Start;
    private LocalTime tier2End;
    private String tier2Amount;
    private LocalTime tier3Start;
    private LocalTime tier3End;
    private String tier3Amount;
    private String remark;
    private Integer rowVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
