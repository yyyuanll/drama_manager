package com.dmstore.dto.response;

import lombok.Data;

@Data
public class NightOverrideSaveResponse {
    private Integer rowVersion;
    private NightOverrideResponse override;
}
