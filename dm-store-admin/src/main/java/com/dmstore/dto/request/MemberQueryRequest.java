package com.dmstore.dto.request;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class MemberQueryRequest extends PageQueryRequest {
    private String keyword;
    private Integer level;
    private Integer status;
    private Long storeId;
}
