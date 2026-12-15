package com.dmstore.service;

import com.dmstore.dto.request.NightShiftOverrideRequest;
import com.dmstore.dto.response.NightShiftOverrideListResponse;
import com.dmstore.dto.response.NightShiftOverrideResponse;

public interface NightShiftOverrideService {

    NightShiftOverrideListResponse listByScriptAndMonth(Long scriptId, String yearMonth);

    NightShiftOverrideResponse create(Long scriptId, NightShiftOverrideRequest request);

    NightShiftOverrideResponse update(Long scriptId, Long overrideId, NightShiftOverrideRequest request);

    Integer delete(Long scriptId, Long overrideId, Integer rowVersion);
}
