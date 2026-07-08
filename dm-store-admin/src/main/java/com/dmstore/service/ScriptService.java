package com.dmstore.service;

import com.dmstore.dto.request.ScriptCreateRequest;
import com.dmstore.dto.request.ScriptQueryRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.ScriptDetailResponse;
import com.dmstore.dto.response.ScriptResponse;

public interface ScriptService {

    ScriptDetailResponse create(ScriptCreateRequest request);

    ScriptDetailResponse update(Long scriptId, ScriptCreateRequest request);

    ScriptDetailResponse getById(Long scriptId);

    PageResult<ScriptResponse> list(ScriptQueryRequest request);

    void delete(Long scriptId);

    void enable(Long scriptId);

    void disable(Long scriptId);
}
