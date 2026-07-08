package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("dm_skill")
public class DmSkill {
    @TableId(type = IdType.ASSIGN_ID)
    private Long skillId;
    private Long dmId;
    private Integer skillType;
    private Long refId;
    private String refName;
    private Integer proficiency;
    private Long characterId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
