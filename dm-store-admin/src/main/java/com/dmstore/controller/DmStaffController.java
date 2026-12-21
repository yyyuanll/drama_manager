package com.dmstore.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.DmSkillBatchRequest;
import com.dmstore.dto.request.DmSkillRequest;
import com.dmstore.dto.request.DmStaffCreateRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.DmSkillResponse;
import com.dmstore.dto.response.DmStaffDetailResponse;
import com.dmstore.dto.response.DmStaffResponse;
import com.dmstore.service.DmStaffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/dm-staff")
@RequiredArgsConstructor
public class DmStaffController {

    private final DmStaffService dmStaffService;

    /** 创建DM */
    @PostMapping
    public ApiResult<DmStaffResponse> create(@Valid @RequestBody DmStaffCreateRequest request) {
        return ApiResult.success(DmStaffResponse.from(dmStaffService.create(request)));
    }

    /** 更新DM */
    @PutMapping("/{id}")
    public ApiResult<DmStaffResponse> update(@PathVariable("id") Long dmId,
                                             @Valid @RequestBody DmStaffCreateRequest request) {
        return ApiResult.success(DmStaffResponse.from(dmStaffService.update(dmId, request)));
    }

    /** 查询DM详情（含技能列表） */
    @GetMapping("/{id}")
    public ApiResult<DmStaffDetailResponse> getById(@PathVariable("id") Long dmId) {
        return ApiResult.success(dmStaffService.getDetail(dmId));
    }

    /** 分页查询DM列表 */
    @GetMapping
    public ApiResult<Page<DmStaffResponse>> list(@RequestParam(defaultValue = "1") Integer page,
                                                  @RequestParam(defaultValue = "20") Integer size,
                                                  @RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) Integer employmentType) {
        return ApiResult.success(dmStaffService.list(page, size, status, employmentType));
    }

    /** 删除DM（标记离职） */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable("id") Long dmId) {
        dmStaffService.delete(dmId);
        return ApiResult.success();
    }

    /** 查询DM的技能列表 */
    @GetMapping("/{id}/skills")
    public ApiResult<List<DmSkillResponse>> getSkills(@PathVariable("id") Long dmId) {
        return ApiResult.success(dmStaffService.getSkills(dmId));
    }

    /** 为DM添加技能 */
    @PostMapping("/{id}/skills")
    public ApiResult<DmSkillResponse> addSkill(@PathVariable("id") Long dmId,
                                                @Valid @RequestBody DmSkillRequest request) {
        return ApiResult.success(dmStaffService.addSkill(dmId, request));
    }

    /** 批量新增具体角色技能 */
    @PostMapping("/{id}/skills/batch")
    public ApiResult<List<DmSkillResponse>> addSkillBatch(@PathVariable("id") Long dmId,
                                                          @Valid @RequestBody DmSkillBatchRequest request) {
        return ApiResult.success(dmStaffService.addSkillBatch(dmId, request));
    }

    /** 移除DM技能 */
    @DeleteMapping("/{id}/skills/{skillId}")
    public ApiResult<Void> removeSkill(@PathVariable("id") Long dmId,
                                        @PathVariable Long skillId) {
        dmStaffService.removeSkill(dmId, skillId);
        return ApiResult.success();
    }
}
