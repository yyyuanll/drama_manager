package com.dmstore.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class NightShiftOverrideListResponse {
    private Integer rowVersion;
    private List<NightShiftOverrideResponse> overrides;
}
