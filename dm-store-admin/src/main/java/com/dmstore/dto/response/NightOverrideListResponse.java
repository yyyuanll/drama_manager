package com.dmstore.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class NightOverrideListResponse {
    private Integer rowVersion;
    private List<NightOverrideResponse> overrides;
}
