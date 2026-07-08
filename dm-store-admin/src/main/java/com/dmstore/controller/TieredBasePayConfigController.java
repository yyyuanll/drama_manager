package com.dmstore.controller;

import com.dmstore.dto.request.TieredBasePayConfigRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.TieredBasePayConfigResponse;
import com.dmstore.service.TieredBasePayConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/tiered-base-pay")
@RequiredArgsConstructor
public class TieredBasePayConfigController {

    private final TieredBasePayConfigService tieredBasePayConfigService;

    /** 查询当前门店的阶梯底薪档位 */
    @GetMapping
    public ApiResult<List<TieredBasePayConfigResponse>> list() {
        return ApiResult.success(tieredBasePayConfigService.list());
    }

    /** 整体保存（替换）当前门店的阶梯底薪档位 */
    @PutMapping
    public ApiResult<List<TieredBasePayConfigResponse>> save(@Valid @RequestBody TieredBasePayConfigRequest request) {
        return ApiResult.success(tieredBasePayConfigService.saveAll(request));
    }
}
