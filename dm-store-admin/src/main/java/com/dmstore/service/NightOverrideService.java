package com.dmstore.service;

import com.dmstore.dto.request.NightOverrideSaveRequest;
import com.dmstore.dto.response.NightOverrideListResponse;
import com.dmstore.dto.response.NightOverrideSaveResponse;

import java.time.LocalDate;

public interface NightOverrideService {

    NightOverrideListResponse list(Long scriptId, String yearMonth);

    NightOverrideSaveResponse replace(Long scriptId, LocalDate openDate, NightOverrideSaveRequest request);
}
