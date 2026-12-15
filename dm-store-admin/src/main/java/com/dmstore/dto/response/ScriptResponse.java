package com.dmstore.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ScriptResponse {

    private Long scriptId;
    private Long storeId;
    private String name;
    private Integer type;
    private Integer difficulty;
    private BigDecimal durationHours;
    private Integer playerMin;
    private Integer playerMax;
    private Integer leadCount;
    private Integer supportCount;
    private Integer cameoCount;
    private String purchaseCost;
    private Boolean isExclusive;
    private String coverUrl;
    private String publisher;
    private String author;
    private String description;
    private Integer status;
    private Integer rowVersion;
    private Integer characterCount;
    private Integer nightEligibleCount;
    private Boolean nightConfigured;
    private Boolean schedulable;
    private String unschedulableReason;
    private List<CharacterResponse> characters;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
