package com.dmstore.service;

import com.dmstore.dto.request.NightShiftConfigSaveRequest;
import com.dmstore.dto.response.NightShiftConfigResponse;

public interface NightShiftConfigService {

    NightShiftConfigResponse getByScript(Long scriptId);

    NightShiftConfigResponse save(Long scriptId, NightShiftConfigSaveRequest request);
}
