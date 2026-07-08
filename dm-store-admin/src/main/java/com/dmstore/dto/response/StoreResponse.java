package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StoreResponse {

    private Long storeId;
    private String storeName;
    private String address;
    private String contactPhone;
    private String businessHours;
    private Integer status;
    private LocalDateTime createdAt;
}
