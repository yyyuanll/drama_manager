package com.dmstore.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.LeaveCreateRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.LeaveResponse;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.LeaveRecord;
import com.dmstore.enums.LeaveTypeEnum;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.service.LeaveRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/leaves")
@RequiredArgsConstructor
public class LeaveRecordController {

    private final LeaveRecordService leaveRecordService;
    private final DmStaffMapper dmStaffMapper;

    /** 创建请假申请 */
    @PostMapping
    public ApiResult<LeaveResponse> create(@Valid @RequestBody LeaveCreateRequest request) {
        LeaveRecord record = leaveRecordService.create(request);
        LeaveResponse rsp = LeaveResponse.from(record);
        fillDmName(rsp, record.getDmId());
        return ApiResult.success(rsp);
    }

    /** 更新请假申请 */
    @PutMapping("/{id}")
    public ApiResult<LeaveResponse> update(@PathVariable("id") Long leaveId,
                                            @Valid @RequestBody LeaveCreateRequest request) {
        LeaveRecord record = leaveRecordService.update(leaveId, request);
        LeaveResponse rsp = LeaveResponse.from(record);
        fillDmName(rsp, record.getDmId());
        return ApiResult.success(rsp);
    }

    /** 删除请假记录 */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable("id") Long leaveId) {
        leaveRecordService.delete(leaveId);
        return ApiResult.success();
    }

    /** 分页查询请假列表 */
    @GetMapping
    public ApiResult<Page<LeaveResponse>> list(@RequestParam(defaultValue = "1") Integer page,
                                                @RequestParam(defaultValue = "20") Integer size,
                                                @RequestParam(required = false) Long dmId,
                                                @RequestParam(required = false) Integer status,
                                                @RequestParam(required = false)
                                                @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
                                                @RequestParam(required = false)
                                                @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return ApiResult.success(leaveRecordService.list(page, size, dmId, status, startDate, endDate));
    }

    /** 查询请假详情 */
    @GetMapping("/{id}")
    public ApiResult<LeaveResponse> getById(@PathVariable("id") Long leaveId) {
        LeaveRecord record = leaveRecordService.getById(leaveId);
        LeaveResponse rsp = LeaveResponse.from(record);
        fillDmName(rsp, record.getDmId());
        return ApiResult.success(rsp);
    }

    private void fillDmName(LeaveResponse rsp, Long dmId) {
        if (dmId != null) {
            DmStaff staff = dmStaffMapper.selectById(dmId);
            if (staff != null) {
                rsp.setDmName(staff.getName());
            }
        }
    }
}
