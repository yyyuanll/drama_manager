package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("script_character")
public class ScriptCharacter {
    @TableId(type = IdType.ASSIGN_ID)
    private Long characterId;
    private Long scriptId;
    private Long storeId;
    private String name;
    private Integer roleType;
    private Integer sortOrder;
    private String attrs;
    private Integer rolePayCents;
    private Boolean nightEligible;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
