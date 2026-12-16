package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class NightConfigResponse {
    private Long scriptId;
    private List<NightTierResponse> tiers;
    private Integer rowVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
