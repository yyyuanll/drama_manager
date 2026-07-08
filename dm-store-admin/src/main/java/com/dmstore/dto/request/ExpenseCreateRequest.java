package com.dmstore.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ExpenseCreateRequest {

    @NotNull(message = "支出类型不能为空")
    private Integer expenseType;

    @NotNull(message = "金额不能为空")
    private BigDecimal amount;

    @NotNull(message = "支出日期不能为空")
    private LocalDate expenseDate;

    private String description;

    private String payee;
}
