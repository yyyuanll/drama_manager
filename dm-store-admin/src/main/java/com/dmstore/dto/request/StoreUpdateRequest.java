package com.dmstore.dto.request;

import lombok.Data;

@Data
public class StoreUpdateRequest {

    private String storeName;

    private String address;

    private String contactPhone;

    private String businessHours;
}
