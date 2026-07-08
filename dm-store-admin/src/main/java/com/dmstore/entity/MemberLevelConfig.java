package com.dmstore.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("member_level_config")
public class MemberLevelConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long configId;
    private Long storeId;
    private Integer level;
    private String levelName;
    private Integer minSpent;
    private Integer discountRate;
    private String iconUrl;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
