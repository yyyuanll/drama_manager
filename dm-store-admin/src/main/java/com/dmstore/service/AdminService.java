package com.dmstore.service;

import com.dmstore.dto.request.StoreUpdateRequest;
import com.dmstore.dto.response.MonthlySummaryResponse;
import com.dmstore.dto.response.StoreResponse;
import com.dmstore.dto.response.StoreStatsResponse;

public interface AdminService {

    StoreStatsResponse getStoreStats();

    MonthlySummaryResponse getMonthlySummary(String yearMonth);

    StoreResponse getStoreInfo();

    void updateStoreInfo(StoreUpdateRequest request);
}
