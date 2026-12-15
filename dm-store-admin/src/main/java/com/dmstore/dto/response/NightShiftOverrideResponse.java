package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class NightShiftOverrideResponse {
    private Long overrideId;
    private Long scriptId;
    private Long storeId;
    private LocalDate overrideDate;
    private Integer overrideType;
    private String tier1Amount;
    private String tier2Amount;
    private String tier3Amount;
    private String description;
    private Integer rowVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
