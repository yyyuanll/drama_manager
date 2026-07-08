package com.dmstore.service;

import com.dmstore.dto.request.NightShiftConfigRequest;
import com.dmstore.dto.response.NightShiftConfigResponse;

public interface NightShiftConfigService {

    NightShiftConfigResponse getByStoreId();

    NightShiftConfigResponse saveOrUpdate(NightShiftConfigRequest request);
}
