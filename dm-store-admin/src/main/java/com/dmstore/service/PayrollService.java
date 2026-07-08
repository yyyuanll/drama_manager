package com.dmstore.service;

import com.dmstore.dto.request.AdjustmentRequest;
import com.dmstore.dto.request.PayrollGenerateRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.PayslipDetailResponse;
import com.dmstore.dto.response.PayslipResponse;

import java.util.List;

public interface PayrollService {

    List<PayslipResponse> generate(PayrollGenerateRequest request);

    PageResult<PayslipResponse> list(String yearMonth, Integer page, Integer size);

    PayslipDetailResponse getDetail(Long payslipId);

    void confirm(List<Long> payslipIds);

    void markPaid(Long payslipId);

    void addAdjustment(Long payslipId, AdjustmentRequest request);

    void removeAdjustment(Long payslipId, Long adjustmentId);
}
