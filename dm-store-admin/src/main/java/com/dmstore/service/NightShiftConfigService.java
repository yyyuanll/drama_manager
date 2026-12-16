package com.dmstore.service;

import com.dmstore.dto.request.NightShiftConfigSaveRequest;
import com.dmstore.dto.response.NightConfigResponse;

public interface NightShiftConfigService {

    NightConfigResponse getByScript(Long scriptId);

    NightConfigResponse save(Long scriptId, NightShiftConfigSaveRequest request);
}
