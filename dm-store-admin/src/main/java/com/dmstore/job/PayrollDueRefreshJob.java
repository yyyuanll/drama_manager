package com.dmstore.job;

import com.dmstore.service.PayrollService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 到期草稿刷新任务：每分钟扫描已有草稿的工资单，将新到期场次纳入草稿。
 * 不创建新工资单、不自动审批、不自动发放。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PayrollDueRefreshJob {

    private final PayrollService payrollService;

    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void refreshDueDrafts() {
        try {
            payrollService.refreshDueDrafts();
        } catch (Exception e) {
            log.warn("到期工资草稿刷新任务异常", e);
        }
    }
}
