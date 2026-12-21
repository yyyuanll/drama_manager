package com.dmstore.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.DmSkillBatchRequest;
import com.dmstore.dto.request.DmSkillRequest;
import com.dmstore.dto.request.DmStaffCreateRequest;
import com.dmstore.dto.response.DmSkillResponse;
import com.dmstore.dto.response.DmStaffDetailResponse;
import com.dmstore.dto.response.DmStaffResponse;
import com.dmstore.entity.DmStaff;

import java.util.List;

public interface DmStaffService {

    /** 创建DM */
    DmStaff create(DmStaffCreateRequest request);

    /** 更新DM */
    DmStaff update(Long dmId, DmStaffCreateRequest request);

    /** 根据ID查询DM */
    DmStaff getById(Long dmId);

    /** 分页查询DM列表，可按status/employmentType过滤 */
    Page<DmStaffResponse> list(Integer page, Integer size, Integer status, Integer employmentType);

    /** 删除DM（软删除/标记离职） */
    void delete(Long dmId);

    /** 为DM添加技能 */
    DmSkillResponse addSkill(Long dmId, DmSkillRequest request);

    /** 批量新增具体角色技能（仅新增显式提交项，整批原子） */
    List<DmSkillResponse> addSkillBatch(Long dmId, DmSkillBatchRequest request);

    /** 移除DM技能 */
    void removeSkill(Long dmId, Long skillId);

    /** 查询DM的所有技能 */
    List<DmSkillResponse> getSkills(Long dmId);

    /** 查询DM详情（含技能列表） */
    DmStaffDetailResponse getDetail(Long dmId);
}
