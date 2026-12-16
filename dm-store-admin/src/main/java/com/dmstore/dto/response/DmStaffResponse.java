package com.dmstore.dto.response;

import com.dmstore.entity.DmStaff;
import com.dmstore.util.MoneyUtil;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class DmStaffResponse {

    private Long dmId;
    private Long storeId;
    private String name;
    private String phone;
    private Integer employmentType;
    private String dailyBasePay;
    private String hourlyBasePay;
    private String defaultLeadPay;
    private String defaultSupportPay;
    private String defaultCameoPay;
    private Integer seniorityMonths;
    private String seniorityBonus;
    private String avatarUrl;
    private String intro;
    private Integer status;
    private LocalDate joinedAt;
    private LocalDate leftAt;
    private Integer rowVersion;
    private List<ScriptSkillGroupResponse> scriptSkills;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static DmStaffResponse from(DmStaff staff) {
        DmStaffResponse rsp = new DmStaffResponse();
        rsp.setDmId(staff.getDmId());
        rsp.setStoreId(staff.getStoreId());
        rsp.setName(staff.getName());
        rsp.setPhone(staff.getPhone());
        rsp.setEmploymentType(staff.getEmploymentType());
        rsp.setDailyBasePay(MoneyUtil.centsToYuanStr(staff.getDailyBasePay()));
        rsp.setHourlyBasePay(MoneyUtil.centsToYuanStr(staff.getHourlyBasePay()));
        rsp.setDefaultLeadPay(MoneyUtil.centsToYuanStr(staff.getDefaultLeadPay()));
        rsp.setDefaultSupportPay(MoneyUtil.centsToYuanStr(staff.getDefaultSupportPay()));
        rsp.setDefaultCameoPay(MoneyUtil.centsToYuanStr(staff.getDefaultCameoPay()));
        rsp.setSeniorityMonths(staff.getSeniorityMonths());
        rsp.setSeniorityBonus(MoneyUtil.centsToYuanStr(staff.getSeniorityBonus()));
        rsp.setAvatarUrl(staff.getAvatarUrl());
        rsp.setIntro(staff.getIntro());
        rsp.setStatus(staff.getStatus());
        rsp.setJoinedAt(staff.getJoinedAt());
        rsp.setLeftAt(staff.getLeftAt());
        rsp.setRowVersion(staff.getRowVersion());
        rsp.setCreatedAt(staff.getCreatedAt());
        rsp.setUpdatedAt(staff.getUpdatedAt());
        return rsp;
    }
}
