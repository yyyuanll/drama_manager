package com.dmstore.dto.response;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScriptDetailResponse extends ScriptResponse {
    private NightConfigResponse nightConfig;
}
