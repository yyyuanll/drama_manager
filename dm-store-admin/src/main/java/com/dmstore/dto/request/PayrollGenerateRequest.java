package com.dmstore.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PayrollGenerateRequest {

    @NotBlank(message = "年月不能为空")
    private String yearMonth;

    private Long storeId;

    /** 可选：指定 DM 则仅生成该 DM 工资单（已存在则覆盖重建）；为空则全店生成（已存在则跳过） */
    private Long dmId;
}
