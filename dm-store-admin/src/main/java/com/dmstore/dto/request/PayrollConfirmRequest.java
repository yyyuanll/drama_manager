package com.dmstore.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class PayrollConfirmRequest {

    @NotEmpty(message = "工资单ID列表不能为空")
    private List<Long> payslipIds;

    /** 工资单ID -> 版本号 */
    private Map<Long, Integer> versions;
}
