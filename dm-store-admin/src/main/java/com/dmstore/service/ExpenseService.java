package com.dmstore.service;

import com.dmstore.dto.request.ExpenseCreateRequest;
import com.dmstore.dto.response.ExpenseResponse;
import com.dmstore.dto.response.PageResult;

import java.time.LocalDate;

public interface ExpenseService {

    PageResult<ExpenseResponse> list(Integer expenseType, LocalDate startDate, LocalDate endDate,
                                     Integer page, Integer size);

    ExpenseResponse getById(Long id);

    ExpenseResponse create(ExpenseCreateRequest request);

    ExpenseResponse update(Long id, ExpenseCreateRequest request);

    void delete(Long id);
}
