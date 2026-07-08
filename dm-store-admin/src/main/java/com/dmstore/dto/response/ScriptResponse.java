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
    private String leadPay;
    private String supportPay;
    private String cameoPay;
    private String purchaseCost;
    private Boolean isExclusive;
    private String coverUrl;
    private String publisher;
    private String author;
    private String description;
    private Integer status;
    private List<CharacterResponse> characters;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
