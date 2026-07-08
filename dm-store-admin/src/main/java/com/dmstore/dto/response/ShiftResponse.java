package com.dmstore.dto.response;

import com.dmstore.util.MoneyUtil;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class ShiftResponse {

    private Long shiftId;
    private Long dmId;
    private String dmName;
    private Long storeId;
    private LocalDate shiftDate;
    private Integer shiftType;
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalTime actualStart;
    private LocalTime actualEnd;
    private Integer status;
    private String basePay;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static String formatMoney(Integer cents) {
        if (cents == null) {
            return "0";
        }
        return MoneyUtil.centsToYuanStr(cents);
    }
}
