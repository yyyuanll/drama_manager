package com.dmstore.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class LeaveCreateRequest {

    @NotNull(message = "DM不能为空")
    private Long dmId;

    @NotNull(message = "请假类型不能为空")
    private Integer leaveType;

    @NotNull(message = "开始日期不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    @NotNull(message = "结束日期不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;

    private LocalTime startTime;

    private LocalTime endTime;

    @NotBlank(message = "请假原因不能为空")
    private String reason;
}
