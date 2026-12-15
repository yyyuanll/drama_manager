package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.entity.PayslipAdjustment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PayslipAdjustmentMapper extends BaseMapper<PayslipAdjustment> {

    @Select("SELECT COALESCE(SUM(amount), 0) FROM payslip_adjustment " +
            "WHERE payslip_id = #{payslipId} AND deleted = 0")
    long sumActiveByPayslip(@Param("payslipId") Long payslipId);
}
