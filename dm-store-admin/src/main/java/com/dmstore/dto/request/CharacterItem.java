package com.dmstore.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
public class CharacterItem {
    private Long characterId;

    @NotBlank(message = "角色名不能为空")
    @Size(max = 100, message = "角色名最多100个字符")
    private String name;

    @NotNull(message = "角色类型不能为空")
    @Min(value = 1, message = "角色类型无效")
    @Max(value = 3, message = "角色类型无效")
    private Integer roleType;

    private Integer sortOrder;

    private Map<String, Object> attrs;

    @NotNull(message = "角色每场工资不能为空")
    @DecimalMin(value = "0.00", message = "角色工资不能为负数")
    @Digits(integer = 8, fraction = 2, message = "角色工资最多两位小数")
    private BigDecimal rolePay;

    @NotNull(message = "参与修仙平分不能为空")
    private Boolean nightEligible;
}
