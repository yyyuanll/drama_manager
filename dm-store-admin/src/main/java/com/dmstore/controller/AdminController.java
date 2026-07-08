package com.dmstore.controller;

import com.dmstore.dto.request.ExpenseCreateRequest;
import com.dmstore.dto.request.StoreUpdateRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.ExpenseResponse;
import com.dmstore.dto.response.MonthlySummaryResponse;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.StoreResponse;
import com.dmstore.dto.response.StoreStatsResponse;
import com.dmstore.service.AdminService;
import com.dmstore.service.ExpenseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final ExpenseService expenseService;

    @GetMapping("/dashboard")
    public ApiResult<StoreStatsResponse> dashboard() {
        return ApiResult.success(adminService.getStoreStats());
    }

    @GetMapping("/monthly-summary")
    public ApiResult<MonthlySummaryResponse> monthlySummary(@RequestParam String yearMonth) {
        return ApiResult.success(adminService.getMonthlySummary(yearMonth));
    }

    @GetMapping("/store")
    public ApiResult<StoreResponse> getStore() {
        return ApiResult.success(adminService.getStoreInfo());
    }

    @PutMapping("/store")
    public ApiResult<Void> updateStore(@RequestBody @Valid StoreUpdateRequest request) {
        adminService.updateStoreInfo(request);
        return ApiResult.success();
    }

    @GetMapping("/expenses")
    public ApiResult<PageResult<ExpenseResponse>> listExpenses(
            @RequestParam(required = false) Integer expenseType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        return ApiResult.success(expenseService.list(expenseType, startDate, endDate, page, size));
    }

    @PostMapping("/expenses")
    public ApiResult<ExpenseResponse> createExpense(@RequestBody @Valid ExpenseCreateRequest request) {
        return ApiResult.success(expenseService.create(request));
    }

    @PutMapping("/expenses/{id}")
    public ApiResult<ExpenseResponse> updateExpense(@PathVariable Long id,
                                                     @RequestBody @Valid ExpenseCreateRequest request) {
        return ApiResult.success(expenseService.update(id, request));
    }

    @DeleteMapping("/expenses/{id}")
    public ApiResult<Void> deleteExpense(@PathVariable Long id) {
        expenseService.delete(id);
        return ApiResult.success();
    }
}
