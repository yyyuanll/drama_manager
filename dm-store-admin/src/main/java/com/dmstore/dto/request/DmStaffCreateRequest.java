package com.dmstore.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class DmStaffCreateRequest {

    @NotBlank(message = "姓名不能为空")
    private String name;

    private String phone;

    @NotNull(message = "雇佣类型不能为空")
    private Integer employmentType;

    /** 每日底薪(元) */
    private BigDecimal dailyBasePay;

    /** 每小时底薪(元) */
    private BigDecimal hourlyBasePay;

    /** 默认主带费(元) */
    private BigDecimal defaultLeadPay;

    /** 默认辅带费(元) */
    private BigDecimal defaultSupportPay;

    /** 默认串场费(元) */
    private BigDecimal defaultCameoPay;

    private Integer seniorityMonths;

    /** 工龄奖(元) */
    private BigDecimal seniorityBonus;

    private String avatarUrl;

    private String intro;

    private LocalDate joinedAt;

    /** 更新时携带的员工版本号 */
    private Integer rowVersion;

    /**
     * 会演的剧本与角色。创建/更新语义：
     * null（缺省）＝不动技能；[]＝确认清空可编辑的具体角色技能；非空＝整组替换。
     */
    private List<@Valid ScriptSkillGroupRequest> scriptSkills;
}
