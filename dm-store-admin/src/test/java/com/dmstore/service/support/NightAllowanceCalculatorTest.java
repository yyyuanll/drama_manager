package com.dmstore.service.support;

import com.dmstore.dto.request.NightShiftConfigRequest;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NightAllowanceCalculatorTest {

    private final NightAllowanceCalculator calculator = new NightAllowanceCalculator();

    private NightRuleSnapshot snapshot(LocalTime s1, LocalTime e1, int f1,
                                       LocalTime s2, LocalTime e2, int f2,
                                       LocalTime s3, LocalTime e3, int f3) {
        NightRuleSnapshot snap = new NightRuleSnapshot();
        snap.setTiers(List.of(tier(1, s1, e1, f1), tier(2, s2, e2, f2), tier(3, s3, e3, f3)));
        return snap;
    }

    private NightRuleSnapshot.Tier tier(int idx, LocalTime s, LocalTime e, int fee) {
        NightRuleSnapshot.Tier t = new NightRuleSnapshot.Tier();
        t.setTier(idx);
        t.setStart(s);
        t.setEnd(e);
        t.setStartSec(s.toSecondOfDay());
        t.setEndSec(e.toSecondOfDay());
        t.setFeeCents(fee);
        return t;
    }

    @Test
    void defaultRuleBoundaryMatching() {
        NightRuleSnapshot snap = snapshot(
                LocalTime.of(22, 0), LocalTime.of(23, 59, 59), 500,
                LocalTime.of(0, 0), LocalTime.of(1, 59, 59), 1000,
                LocalTime.of(2, 0), LocalTime.of(5, 59, 59), 1500);
        assertThat(calculator.matchTier(snap, LocalTime.of(21, 59, 59))).isNull();
        assertThat(calculator.matchTier(snap, LocalTime.of(22, 0, 0))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalTime.of(23, 59, 59))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalTime.of(0, 0, 0))).isEqualTo(2);
        assertThat(calculator.matchTier(snap, LocalTime.of(1, 59, 59))).isEqualTo(2);
        assertThat(calculator.matchTier(snap, LocalTime.of(2, 0, 0))).isEqualTo(3);
        assertThat(calculator.matchTier(snap, LocalTime.of(5, 59, 59))).isEqualTo(3);
        assertThat(calculator.matchTier(snap, LocalTime.of(6, 0, 0))).isNull();
    }

    @Test
    void crossMidnightTierMatching() {
        NightRuleSnapshot snap = snapshot(
                LocalTime.of(23, 0), LocalTime.of(0, 59, 59), 800,
                LocalTime.of(1, 0), LocalTime.of(2, 59, 59), 1600,
                LocalTime.of(3, 0), LocalTime.of(4, 59, 59), 2400);
        assertThat(calculator.matchTier(snap, LocalTime.of(23, 30))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalTime.of(0, 30))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalTime.of(0, 59, 59))).isEqualTo(1);
        assertThat(calculator.matchTier(snap, LocalTime.of(1, 0))).isEqualTo(2);
        assertThat(calculator.matchTier(snap, LocalTime.of(5, 0))).isNull();
    }

    @Test
    void overlappingTiersRejected() {
        assertThatThrownBy(() -> calculator.validateTimes(
                LocalTime.of(22, 0), LocalTime.of(23, 59, 59),
                LocalTime.of(23, 59, 59), LocalTime.of(1, 59, 59),
                LocalTime.of(2, 0), LocalTime.of(5, 59, 59)))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.NIGHT_RULE_INVALID.getCode()));
    }

    @Test
    void crossMidnightOverlapRejected() {
        assertThatThrownBy(() -> calculator.validateTimes(
                LocalTime.of(23, 0), LocalTime.of(2, 0),
                LocalTime.of(1, 0), LocalTime.of(3, 0),
                LocalTime.of(4, 0), LocalTime.of(5, 0)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void zeroLengthTierRejected() {
        assertThatThrownBy(() -> calculator.validateTimes(
                LocalTime.of(22, 0), LocalTime.of(22, 0),
                LocalTime.of(0, 0), LocalTime.of(1, 0),
                LocalTime.of(2, 0), LocalTime.of(3, 0)))
                .isInstanceOf(BusinessException.class);
    }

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
    void validateConfigRequiredAmounts() {
        NightShiftConfigRequest req = new NightShiftConfigRequest();
        req.setTier1Start(LocalTime.of(22, 0));
        req.setTier1End(LocalTime.of(23, 59, 59));
        req.setTier1Amount(new BigDecimal("5.00"));
        req.setTier2Start(LocalTime.of(0, 0));
        req.setTier2End(LocalTime.of(1, 59, 59));
        req.setTier2Amount(new BigDecimal("10.00"));
        req.setTier3Start(LocalTime.of(2, 0));
        req.setTier3End(LocalTime.of(5, 59, 59));
        req.setTier3Amount(new BigDecimal("15.00"));
        assertThat(calculator.validateConfigAndConvert(req)).containsExactly(500, 1000, 1500);
    }
}
