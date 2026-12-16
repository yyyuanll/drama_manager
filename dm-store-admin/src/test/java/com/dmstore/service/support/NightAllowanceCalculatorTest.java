package com.dmstore.service.support;

import com.dmstore.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NightAllowanceCalculatorTest {

    private final NightAllowanceCalculator calculator = new NightAllowanceCalculator();

    @Test
    void distributeRemainderByDmAscending() {
        Map<Long, Integer> shares = calculator.distribute(1000, List.of(30L, 10L, 20L));
        assertThat(shares.get(10L)).isEqualTo(334);
        assertThat(shares.get(20L)).isEqualTo(333);
        assertThat(shares.get(30L)).isEqualTo(333);
        assertThat(shares.values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(1000);
    }

    @Test
    void distributeNoRecipients() {
        assertThat(calculator.distribute(1000, List.of())).isEmpty();
    }

    @Test
    void distributedTotalOnlyWhenPositivePoolAndRecipients() {
        assertThat(calculator.distributedTotal(1000, 2)).isEqualTo(1000);
        assertThat(calculator.distributedTotal(0, 2)).isZero();
        assertThat(calculator.distributedTotal(1000, 0)).isZero();
    }

    @Test
    void strictMoneyConversion() {
        assertThat(calculator.toCentsStrict(new BigDecimal("150.00"))).isEqualTo(15000);
        assertThat(calculator.toCentsStrict(new BigDecimal("0"))).isEqualTo(0);
        assertThatThrownBy(() -> calculator.toCentsStrict(new BigDecimal("0.001")))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> calculator.toCentsStrict(new BigDecimal("-1")))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> calculator.toCentsStrict(new BigDecimal("21474836.48")))
                .isInstanceOf(BusinessException.class);
        assertThat(calculator.toCentsStrict(new BigDecimal("21474836.47"))).isEqualTo(2147483647);
    }

    @Test
    void snapshotRoundTrip() {
        NightRuleSnapshot snap = new NightRuleSnapshot();
        snap.setScriptId(901L);
        snap.setScriptVersion(3L);
        snap.setOpenDate(LocalDate.of(2026, 12, 31));
        NightRuleSnapshot.Tier t = new NightRuleSnapshot.Tier();
        t.setTierNo(1);
        t.setDayOffset(0);
        t.setStartTime(LocalTime.of(23, 0));
        t.setBaseCents(2000);
        t.setOverrideCents(3500);
        t.setEffectiveCents(3500);
        snap.setTiers(List.of(t));

        String json = calculator.serialize(snap);
        NightRuleSnapshot back = calculator.deserialize(json);
        assertThat(back.getScriptId()).isEqualTo(901L);
        assertThat(back.getOpenDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(back.getTiers()).hasSize(1);
        assertThat(back.getTiers().get(0).getEffectiveCents()).isEqualTo(3500);
    }
}
