package com.dmstore.service;

import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.TransactionResponse;

public interface TransactionRecordService {
    PageResult<TransactionResponse> queryPage(Integer page, Integer size, Long memberId, Integer transType, String startDate, String endDate);
}
