package com.dmstore.dto.request;

import lombok.Data;

@Data
public class PageQueryRequest {
    private Integer page = 1;
    private Integer size = 20;

    public int getOffset() {
        return (page - 1) * size;
    }
}
