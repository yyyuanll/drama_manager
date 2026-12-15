package com.dmstore.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyUtil {

    /** 单笔金额上限（元），对应 int 分值范围 */
    public static final BigDecimal MAX_YUAN = new BigDecimal("21474836.47");

    private MoneyUtil() {}

    /** 元转分（宽松模式，保留给会员等既有模块） */
    public static int yuanToCents(BigDecimal yuan) {
        if (yuan == null) {
            return 0;
        }
        return yuan.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
    }

    /**
     * 严格元转分：先做精度与范围校验再 movePointRight(2).intValueExact()。
     * 适用于剧本角色工资、修仙补贴、调整金额等需要精确入库的场景。
     */
    public static int yuanToCentsStrict(BigDecimal yuan) {
        if (yuan == null) {
            throw new IllegalArgumentException("金额不能为空");
        }
        BigDecimal stripped = yuan.stripTrailingZeros();
        if (stripped.scale() > 2) {
            throw new IllegalArgumentException("金额最多保留两位小数");
        }
        if (stripped.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("金额不能为负数");
        }
        if (stripped.compareTo(MAX_YUAN) > 0) {
            throw new IllegalArgumentException("金额超出范围");
        }
        return stripped.movePointRight(2).intValueExact();
    }

    /** 分转元 */
    public static BigDecimal centsToYuan(int cents) {
        return centsToYuan((long) cents);
    }

    /** 分转元（long） */
    public static BigDecimal centsToYuan(long cents) {
        return BigDecimal.valueOf(cents).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /** 分转元字符串（两位小数） */
    public static String centsToYuanStr(int cents) {
        return centsToYuanStr((long) cents);
    }

    /** 分转元字符串（long，两位小数） */
    public static String centsToYuanStr(long cents) {
        return centsToYuan(cents).toPlainString();
    }
}
