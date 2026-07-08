package com.dmstore.service;

import com.dmstore.dto.request.NightShiftOverrideRequest;
import com.dmstore.dto.request.PageQueryRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.entity.NightShiftOverride;

import java.util.List;

public interface NightShiftOverrideService {

    List<NightShiftOverride> listByStoreIdAndMonth(String yearMonth);

    NightShiftOverride create(NightShiftOverrideRequest request);

    NightShiftOverride update(Long overrideId, NightShiftOverrideRequest request);

    void delete(Long overrideId);
}
