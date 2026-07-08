package com.dmstore.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SeatGrantRequest {
    @NotNull(message = "会员ID不能为空")
    private Long memberId;

    @NotNull(message = "赠送类型不能为空")
    private Integer grantType;

    @NotNull(message = "赠送数量不能为空")
    @Min(value = 1, message = "赠送数量至少为1")
    private Integer grantCount;

    private LocalDateTime expiredAt;

    private String remark;
}
