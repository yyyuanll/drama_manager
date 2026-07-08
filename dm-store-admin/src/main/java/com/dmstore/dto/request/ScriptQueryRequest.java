package com.dmstore.dto.request;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScriptQueryRequest extends PageQueryRequest {

    private String keyword;

    private Integer type;

    private Integer status;

    private Integer difficulty;
}
