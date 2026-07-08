package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ExpenseResponse {

    private Long expenseId;
    private Long storeId;
    private Integer expenseType;
    private String expenseTypeText;
    private String amount;
    private LocalDate expenseDate;
    private String description;
    private String payee;
    private Long createdBy;
    private String createdByName;
    private LocalDateTime createdAt;
}
