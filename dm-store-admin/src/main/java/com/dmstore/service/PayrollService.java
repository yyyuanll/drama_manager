package com.dmstore.service;

import com.dmstore.dto.request.AdjustmentRequest;
import com.dmstore.dto.request.PayrollGenerateRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.PayslipDetailResponse;
import com.dmstore.dto.response.PayslipResponse;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface PayrollService {

    List<PayslipResponse> generate(PayrollGenerateRequest request);

    PageResult<PayslipResponse> list(String yearMonth, Integer page, Integer size);

    PayslipDetailResponse getDetail(Long payslipId);

    void confirm(List<Long> payslipIds, Map<Long, Integer> versions);

    void markPaid(Long payslipId);

    void addAdjustment(Long payslipId, AdjustmentRequest request);

    void removeAdjustment(Long payslipId, Long adjustmentId);

    /** 排班/实际时间变更后，在调用方事务内刷新指定 DM 与月份的已有草稿 */
    void refreshDrafts(Long storeId, Collection<Long> dmIds, Collection<String> yearMonths);

    /** 定时任务入口：扫描已有草稿本水位后新到期的场次并刷新 */
    void refreshDueDrafts();
}
