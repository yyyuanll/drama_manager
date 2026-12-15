package com.dmstore.controller;

import com.dmstore.dto.request.AdjustmentRequest;
import com.dmstore.dto.request.PayrollConfirmRequest;
import com.dmstore.dto.request.PayrollGenerateRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.PayslipDetailResponse;
import com.dmstore.dto.response.PayslipResponse;
import com.dmstore.service.PayrollService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payroll")
@RequiredArgsConstructor
public class PayrollController {

    private final PayrollService payrollService;

    @PostMapping("/generate")
    public ApiResult<List<PayslipResponse>> generate(@RequestBody @Valid PayrollGenerateRequest request) {
        List<PayslipResponse> result = payrollService.generate(request);
        return ApiResult.success(result);
    }

    @GetMapping
    public ApiResult<PageResult<PayslipResponse>> list(
            @RequestParam(required = false) String yearMonth,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        PageResult<PayslipResponse> result = payrollService.list(yearMonth, page, size);
        return ApiResult.success(result);
    }

    @GetMapping("/{id}")
    public ApiResult<PayslipDetailResponse> getDetail(@PathVariable Long id) {
        PayslipDetailResponse result = payrollService.getDetail(id);
        return ApiResult.success(result);
    }

    @PutMapping("/confirm")
    public ApiResult<Void> confirm(@RequestBody @Valid PayrollConfirmRequest request) {
        payrollService.confirm(request.getPayslipIds(), request.getVersions());
        return ApiResult.success();
    }

    @PutMapping("/{id}/paid")
    public ApiResult<Void> markPaid(@PathVariable Long id) {
        payrollService.markPaid(id);
        return ApiResult.success();
    }

    @PostMapping("/{id}/adjustments")
    public ApiResult<Void> addAdjustment(@PathVariable Long id,
                                         @RequestBody @Valid AdjustmentRequest request) {
        request.setPayslipId(id);
        payrollService.addAdjustment(id, request);
        return ApiResult.success();
    }

    @DeleteMapping("/{id}/adjustments/{adjustmentId}")
    public ApiResult<Void> removeAdjustment(@PathVariable Long id,
                                            @PathVariable Long adjustmentId) {
        payrollService.removeAdjustment(id, adjustmentId);
        return ApiResult.success();
    }
}
