package com.dmstore.controller;

import com.dmstore.dto.request.MemberCreateRequest;
import com.dmstore.dto.request.MemberDeductRequest;
import com.dmstore.dto.request.MemberQueryRequest;
import com.dmstore.dto.request.MemberRechargeRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.MemberDetailResponse;
import com.dmstore.dto.response.MemberResponse;
import com.dmstore.dto.response.PageResult;
import com.dmstore.entity.SeatLockHistory;
import com.dmstore.mapper.SeatLockHistoryMapper;
import com.dmstore.dto.response.TransactionResponse;
import com.dmstore.entity.MemberLevelConfig;
import com.dmstore.service.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;
    private final SeatLockHistoryMapper seatLockHistoryMapper;

    @PostMapping
    public ApiResult<MemberResponse> create(@Valid @RequestBody MemberCreateRequest request) {
        return ApiResult.success(memberService.create(request));
    }

    @GetMapping
    public ApiResult<PageResult<MemberResponse>> list(@Valid MemberQueryRequest request) {
        return ApiResult.success(memberService.queryPage(request));
    }

    @GetMapping("/transactions")
    public ApiResult<PageResult<TransactionResponse>> allTransactions(
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Integer paymentMethod,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return ApiResult.success(memberService.queryAllTransactions(page, size, keyword, type, paymentMethod, startDate, endDate));
    }

    @GetMapping("/{id}")
    public ApiResult<MemberDetailResponse> detail(@PathVariable("id") Long memberId) {
        return ApiResult.success(memberService.getDetail(memberId));
    }

    @PutMapping("/{id}")
    public ApiResult<MemberResponse> update(@PathVariable("id") Long memberId, @Valid @RequestBody MemberCreateRequest request) {
        return ApiResult.success(memberService.update(memberId, request));
    }

    @PostMapping("/{id}/recharge")
    public ApiResult<Void> recharge(@PathVariable("id") Long memberId,
                                     @Valid @RequestBody MemberRechargeRequest request) {
        request.setMemberId(memberId);
        memberService.recharge(request);
        return ApiResult.success();
    }

    @PostMapping("/{id}/deduct")
    public ApiResult<Void> deduct(@PathVariable("id") Long memberId,
                                   @Valid @RequestBody MemberDeductRequest request) {
        request.setMemberId(memberId);
        memberService.deduct(request);
        return ApiResult.success();
    }

    @PostMapping("/{id}/freeze")
    public ApiResult<Void> freeze(@PathVariable("id") Long memberId) {
        memberService.freeze(memberId);
        return ApiResult.success();
    }

    @PostMapping("/{id}/seat-lock")
    public ApiResult<Integer> adjustSeatLock(@PathVariable("id") Long memberId,
                                             @RequestParam("delta") Integer delta) {
        return ApiResult.success(memberService.adjustSeatLock(memberId, delta));
    }

    @GetMapping("/{id}/seat-lock/history")
    public ApiResult<List<SeatLockHistory>> getSeatLockHistory(@PathVariable("id") Long memberId) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SeatLockHistory> wrapper =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(SeatLockHistory::getMemberId, memberId)
                .orderByDesc(SeatLockHistory::getCreatedAt);
        return ApiResult.success(seatLockHistoryMapper.selectList(wrapper));
    }

    @PostMapping("/{id}/unfreeze")
    public ApiResult<Void> unfreeze(@PathVariable("id") Long memberId) {
        memberService.unfreeze(memberId);
        return ApiResult.success();
    }

    @GetMapping("/{id}/transactions")
    public ApiResult<PageResult<TransactionResponse>> transactions(
            @PathVariable("id") Long memberId,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size,
            @RequestParam(required = false) Integer transType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return ApiResult.success(memberService.queryTransactions(memberId, page, size, transType, startDate, endDate));
    }

    @GetMapping("/{id}/balance")
    public ApiResult<BigDecimal> balance(@PathVariable("id") Long memberId) {
        return ApiResult.success(memberService.getBalance(memberId));
    }

    @GetMapping("/level-configs")
    public ApiResult<List<MemberLevelConfig>> levelConfigs() {
        return ApiResult.success(memberService.getLevelConfigs());
    }

    @PutMapping("/level-configs/{id}")
    public ApiResult<MemberLevelConfig> updateLevelConfig(@PathVariable("id") Long configId, @RequestBody MemberLevelConfig config) {
        return ApiResult.success(memberService.updateLevelConfig(configId, config));
    }
}
