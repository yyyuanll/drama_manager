package com.dmstore.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyUtil {

    private MoneyUtil() {}

    /** 元转分 */
    public static int yuanToCents(BigDecimal yuan) {
        return yuan.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
    }

    /** 分转元 */
    public static BigDecimal centsToYuan(int cents) {
        return BigDecimal.valueOf(cents).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /** 分转元字符串 */
    public static String centsToYuanStr(int cents) {
        return centsToYuan(cents).toString();
    }
}
