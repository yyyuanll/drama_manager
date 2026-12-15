package com.dmstore.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dmstore.dto.StoreMonthRow;
import com.dmstore.entity.Payslip;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface PayslipMapper extends BaseMapper<Payslip> {

    @Select("SELECT * FROM payslip WHERE store_id = #{storeId} AND dm_id = #{dmId} " +
            "AND `year_month` = #{yearMonth} AND deleted = 0 FOR UPDATE")
    Payslip lockByDmMonth(@Param("storeId") Long storeId,
                          @Param("dmId") Long dmId,
                          @Param("yearMonth") String yearMonth);

    @Select("SELECT * FROM payslip WHERE payslip_id = #{payslipId} AND store_id = #{storeId} " +
            "AND deleted = 0 FOR UPDATE")
    Payslip lockById(@Param("storeId") Long storeId, @Param("payslipId") Long payslipId);

    @Select("SELECT * FROM payslip WHERE store_id = #{storeId} AND `year_month` = #{yearMonth}")
    List<Payslip> selectAllByStoreMonth(@Param("storeId") Long storeId,
                                        @Param("yearMonth") String yearMonth);

    @Select("SELECT * FROM payslip WHERE dm_id = #{dmId} AND `year_month` = #{yearMonth} LIMIT 1")
    Payslip selectAnyByDmMonth(@Param("dmId") Long dmId, @Param("yearMonth") String yearMonth);

    List<StoreMonthRow> selectDraftStoreMonths();

    List<Long> selectDueDraftDmIds(@Param("storeId") Long storeId,
                                   @Param("yearMonth") String yearMonth,
                                   @Param("monthStart") LocalDate monthStart,
                                   @Param("nextMonthStart") LocalDate nextMonthStart,
                                   @Param("asOf") LocalDateTime asOf);
}
