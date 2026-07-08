package com.dmstore.service;

import com.dmstore.dto.request.MemberCreateRequest;
import com.dmstore.dto.request.MemberDeductRequest;
import com.dmstore.dto.request.MemberQueryRequest;
import com.dmstore.dto.request.MemberRechargeRequest;
import com.dmstore.dto.response.MemberDetailResponse;
import com.dmstore.dto.response.MemberResponse;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.TransactionResponse;
import com.dmstore.entity.MemberLevelConfig;

import java.math.BigDecimal;
import java.util.List;

public interface MemberService {
    MemberResponse create(MemberCreateRequest request);
    MemberResponse update(Long memberId, MemberCreateRequest request);
    MemberDetailResponse getDetail(Long memberId);
    PageResult<MemberResponse> queryPage(MemberQueryRequest request);
    void recharge(MemberRechargeRequest request);
    void deduct(MemberDeductRequest request);
    void freeze(Long memberId);
    void unfreeze(Long memberId);
    PageResult<TransactionResponse> queryTransactions(Long memberId, Integer page, Integer size, Integer transType, String startDate, String endDate);
    PageResult<TransactionResponse> queryAllTransactions(Integer page, Integer size, String keyword, Integer type, Integer paymentMethod, String startDate, String endDate);
    BigDecimal getBalance(Long memberId);
    List<MemberLevelConfig> getLevelConfigs();
    MemberLevelConfig updateLevelConfig(Long configId, MemberLevelConfig config);

    Integer adjustSeatLock(Long memberId, int delta);
}
