package com.dmstore.service.support;

import com.dmstore.dto.NightTierRow;
import com.dmstore.dto.request.NightConfigRequest;
import com.dmstore.dto.request.NightTierRequest;
import com.dmstore.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NightTierCalculatorTest {

    private final NightTierCalculator calculator = new NightTierCalculator();

    private NightTierRequest tier(int no, int offset, String time, String amount) {
        NightTierRequest t = new NightTierRequest();
        t.setTierNo(no);
        t.setDayOffset(offset);
        t.setStartTime(LocalTime.parse(time));
        t.setAmount(new BigDecimal(amount));
        return t;
    }

    private NightConfigRequest config(List<NightTierRequest> tiers) {
        NightConfigRequest c = new NightConfigRequest();
        c.setTiers(tiers);
        return c;
    }

    private NightRuleSnapshot snapshot(List<NightTierRow> rows) {
        return calculator.buildSnapshot(rows, 901L, 1L, LocalDate.of(2026, 12, 31));
    }

    private NightTierRow row(int no, int offset, String time, int base, Integer override) {
        NightTierRow r = new NightTierRow();
        r.setTierNo(no);
        r.setDayOffset(offset);
        r.setStartTime(LocalTime.parse(time));
        r.setBaseCents(base);
        r.setOverrideCents(override);
        r.setEffectiveCents(override != null ? override : base);
        return r;
    }

    // ========== 校验 ==========

    @Test
    void singleTierValid() {
        List<NightRuleSnapshot.Tier> tiers = calculator.validateAndConvert(
                config(List.of(tier(1, 0, "23:00:00", "20.00"))));
        assertThat(tiers).hasSize(1);
        assertThat(tiers.get(0).getBaseCents()).isEqualTo(2000);
    }

    @Test
    void missingTierNoRejected() {
        assertThatThrownBy(() -> calculator.validateAndConvert(
                config(List.of(tier(2, 1, "02:00:00", "40.00")))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void duplicateTierNoRejected() {
        assertThatThrownBy(() -> calculator.validateAndConvert(
                config(List.of(tier(1, 0, "23:00:00", "20.00"), tier(1, 1, "02:00:00", "40.00")))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void reversedOrderRejected() {
        // 第一档次日 02:00，第二档当日 02:00 → 第二档起算点早于第一档
        assertThatThrownBy(() -> calculator.validateAndConvert(
                config(List.of(tier(1, 1, "02:00:00", "20.00"), tier(2, 0, "02:00:00", "40.00")))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void sameClockDifferentOffsetValid() {
        List<NightRuleSnapshot.Tier> tiers = calculator.validateAndConvert(
                config(List.of(tier(1, 0, "02:00:00", "20.00"), tier(2, 1, "02:00:00", "40.00"))));
        assertThat(tiers).hasSize(2);
    }

    @Test
    void offsetOutOfRangeRejected() {
        assertThatThrownBy(() -> calculator.validateAndConvert(
                config(List.of(tier(1, 2, "02:00:00", "20.00")))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void invalidAmountRejected() {
        assertThatThrownBy(() -> calculator.validateAndConvert(
                config(List.of(tier(1, 0, "23:00:00", "-1")))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> calculator.validateAndConvert(
                config(List.of(tier(1, 0, "23:00:00", "0.001")))))
                .isInstanceOf(BusinessException.class);
        assertThat(calculator.validateAndConvert(
                config(List.of(tier(1, 0, "23:00:00", "0")))).get(0).getBaseCents()).isZero();
    }

    // ========== 命中（2.5 示例） ==========

    private final List<NightTierRow> THREE_TIERS = List.of(
            row(1, 0, "23:00:00", 2000, null),
            row(2, 1, "02:00:00", 4000, null),
            row(3, 1, "04:30:00", 5500, null));

    @Test
    void matchTierBoundaries() {
        NightRuleSnapshot snap = snapshot(THREE_TIERS);
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2026, 12, 31, 22, 59, 59))).isNull();
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2026, 12, 31, 23, 0, 0))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 1, 59, 59))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 2, 0, 0))).isEqualTo(2);
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 2, 30, 0))).isEqualTo(2);
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 4, 30, 0))).isEqualTo(3);
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 9, 0, 0))).isEqualTo(3);
    }

    @Test
    void singleTier_noCutoff() {
        NightRuleSnapshot snap = snapshot(List.of(row(1, 0, "23:00:00", 2000, null)));
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 9, 0, 0))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalDateTime.of(2026, 12, 31, 22, 0, 0))).isNull();
    }

    @Test
    void highestReachedTierNotMaxAmount() {
        // 第1档 40 元，第2档 20 元 → 次日 02:30 只发第2档 20 元
        NightRuleSnapshot snap = snapshot(List.of(
                row(1, 0, "23:00:00", 4000, null),
                row(2, 1, "02:00:00", 2000, null)));
        Integer tier = calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 2, 30, 0));
        assertThat(tier).isEqualTo(2);
        assertThat(calculator.effectiveCents(snap, tier)).isEqualTo(2000);
    }

    @Test
    void overrideUsedOnlyForOpenDateTier() {
        // 开场日(12-31)第二档覆盖 35 元；次日(01-01)的覆盖属于另一场，不影响本场快照
        NightRuleSnapshot snap = snapshot(List.of(
                row(1, 0, "23:00:00", 2000, null),
                row(2, 1, "02:00:00", 4000, 3500)));
        Integer tier = calculator.matchTier(snap, LocalDateTime.of(2027, 1, 1, 2, 30, 0));
        assertThat(tier).isEqualTo(2);
        assertThat(calculator.effectiveCents(snap, tier)).isEqualTo(3500);
    }
}
