package com.dmstore.dto.response;

import com.dmstore.entity.LeaveRecord;
import com.dmstore.enums.LeaveStatusEnum;
import com.dmstore.enums.LeaveTypeEnum;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class LeaveResponse {

    private Long leaveId;
    private Long dmId;
    private String dmName;
    private Long storeId;
    private Integer leaveType;
    private String leaveTypeName;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String reason;
    private Integer status;
    private String statusName;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String rejectReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static LeaveResponse from(LeaveRecord record) {
        LeaveResponse rsp = new LeaveResponse();
        rsp.setLeaveId(record.getLeaveId());
        rsp.setDmId(record.getDmId());
        rsp.setStoreId(record.getStoreId());
        rsp.setLeaveType(record.getLeaveType());
        rsp.setStartDate(record.getStartDate());
        rsp.setEndDate(record.getEndDate());
        rsp.setStartTime(record.getStartTime());
        rsp.setEndTime(record.getEndTime());
        rsp.setReason(record.getReason());
        rsp.setStatus(record.getStatus());
        rsp.setApprovedBy(record.getApprovedBy());
        rsp.setApprovedAt(record.getApprovedAt());
        rsp.setRejectReason(record.getRejectReason());
        rsp.setCreatedAt(record.getCreatedAt());
        rsp.setUpdatedAt(record.getUpdatedAt());

        // translate status
        LeaveStatusEnum statusEnum = getByCode(LeaveStatusEnum.class, record.getStatus());
        if (statusEnum != null) {
            rsp.setStatusName(statusEnum.getName());
        }
        // translate leave type
        LeaveTypeEnum typeEnum = getByCode(LeaveTypeEnum.class, record.getLeaveType());
        if (typeEnum != null) {
            rsp.setLeaveTypeName(typeEnum.getName());
        }
        return rsp;
    }

    private static <E extends Enum<E>> E getByCode(Class<E> enumClass, Integer code) {
        if (code == null) return null;
        for (E e : enumClass.getEnumConstants()) {
            try {
                if (e.getClass().getMethod("getCode").invoke(e).equals(code)) {
                    return e;
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
