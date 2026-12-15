package com.dmstore.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PayrollGenerateRequest {

    @NotBlank(message = "年月不能为空")
    private String yearMonth;

    /** 可选：指定 DM 则仅生成/重算该 DM（非草稿明确报错）；为空则全店处理 */
    private Long dmId;
}
