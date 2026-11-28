package com.splitmate.repositories;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

public final class GroupMoney {
    private static final Pattern RUPEE_AMOUNT = Pattern.compile("[0-9]+(?:\\.[0-9]{1,2})?");

    private GroupMoney() {}

    public static long parsePaise(String value) {
        if (value == null || !RUPEE_AMOUNT.matcher(value.trim()).matches()) {
            throw new IllegalArgumentException("Enter an amount with at most two decimal places.");
        }
        try {
            return new BigDecimal(value.trim()).setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2).longValueExact();
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Amount is too large.", ex);
        }
    }

    public static String formatRupees(long paise) {
        return BigDecimal.valueOf(paise, 2).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    public static long add(long left, long right) {
        if ((right > 0 && left > Long.MAX_VALUE - right) ||
                (right < 0 && left < Long.MIN_VALUE - right)) {
            throw new IllegalArgumentException("Group total exceeds the supported monetary range.");
        }
        return left + right;
    }

    public static long subtract(long left, long right) {
        if ((right < 0 && left > Long.MAX_VALUE + right) ||
                (right > 0 && left < Long.MIN_VALUE + right)) {
            throw new IllegalArgumentException("Group total exceeds the supported monetary range.");
        }
        return left - right;
    }
}
