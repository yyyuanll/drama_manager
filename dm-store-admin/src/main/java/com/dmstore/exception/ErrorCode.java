package com.dmstore.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {

    SUCCESS(200, "success"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或token已过期"),
    FORBIDDEN(403, "无权限"),
    NOT_FOUND(404, "资源不存在"),
    CONFLICT(409, "数据冲突"),
    INTERNAL_ERROR(500, "服务器内部错误"),

    // Auth
    USERNAME_OR_PASSWORD_ERROR(1001, "用户名或密码错误"),
    USER_DISABLED(1002, "账号已被禁用"),
    TOKEN_EXPIRED(1003, "token已过期"),
    USERNAME_ALREADY_EXISTS(1004, "用户名已存在"),

    // Member
    MEMBER_NOT_FOUND(2001, "会员不存在"),
    MEMBER_FROZEN(2002, "会员已冻结"),
    INSUFFICIENT_BALANCE(2003, "余额不足"),
    MEMBER_PHONE_DUPLICATE(2004, "手机号已存在"),
    MEMBER_SEAT_LOCK_INVALID(2005, "锁人次数增减值无效或低于0"),

    // Seat
    SEAT_ACTIVITY_NOT_FOUND(2101, "席次活动不存在"),
    SEAT_ACTIVITY_EXPIRED(2102, "席次活动已过期"),
    SEAT_INSUFFICIENT(2103, "可用席次不足"),
    SEAT_ALREADY_LOCKED(2104, "席次已被锁定"),

    // Script
    SCRIPT_NOT_FOUND(3001, "剧本不存在"),
    NIGHT_SHIFT_CONFIG_NOT_FOUND(3002, "修仙配置不存在"),
    ROLE_PRICE_REQUIRED(3003, "角色工资未配置"),
    NIGHT_RULE_INVALID(3004, "修仙规则无效"),
    NIGHT_RULE_NOT_CONFIGURED(3005, "请先配置本剧本的修仙规则"),
    NIGHT_TIER_REQUIRED(3006, "修仙档位不完整"),
    NIGHT_TIER_ORDER(3007, "修仙档位顺序无效"),
    NIGHT_TIER_IN_USE(3008, "该档仍被特殊日覆盖引用"),

    // Schedule
    DM_NOT_FOUND(4001, "DM不存在"),
    DM_NOT_AVAILABLE(4002, "DM在该时段不可用"),
    DM_ON_LEAVE(4003, "DM在请假中"),
    SCHEDULE_NOT_FOUND(4004, "排班不存在"),
    SCHEDULE_CONFLICT(4005, "排班时间冲突"),
    LEAVE_NOT_FOUND(4006, "请假记录不存在"),
    CHARACTER_ASSIGNMENT_REQUIRED(4007, "主角角色必须全部分配DM"),
    INVALID_ASSIGNMENT(4008, "排班角色分配无效"),
    MAJOR_ROLE_CONFLICT(4009, "DM在该时段已有主角排班"),
    STALE_VERSION(4010, "数据版本已过期，请刷新后重试"),
    ROOM_CONFLICT(4011, "房间在该时段已被占用"),
    DM_SKILL_INVALID(4012, "角色技能配置无效"),
    SKILL_ROLE_REQUIRED(4013, "所选剧本必须至少选择一个角色"),
    SKILL_ROLE_MISMATCH(4014, "角色不属于所选剧本或已失效"),
    SKILL_IN_USE(4015, "该角色技能仍被进行中或未来排班引用"),

    // Payroll
    PAYSLIP_NOT_FOUND(5001, "工资单不存在"),
    PAYSLIP_ALREADY_CONFIRMED(5002, "工资单已确认，无法修改"),
    PAYSLIP_ALREADY_PAID(5003, "工资单已发放"),
    PAYROLL_LOCKED(5004, "受影响工资单已确认或已发放，请走差额调整"),
    PAYROLL_INCOMPLETE(5005, "工资数据不完整"),

    // Admin
    STORE_NOT_FOUND(6001, "门店不存在"),
    EXPENSE_NOT_FOUND(6002, "支出记录不存在");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
