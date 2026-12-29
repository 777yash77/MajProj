package com.playgrid.shared.util;

import java.util.ArrayList;
import java.util.List;

/** Integer paise arithmetic helpers (INR). Never use floating point for money. */
public final class MoneyUtils {
    private MoneyUtils() {}

    /**
     * Splits totalPaise deterministically across {@code count} payers.
     * Residual paise are distributed +1 to the earliest payers in sorted order.
     */
    public static List<Long> splitEqualPaise(long totalPaise, int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("count must be positive");
        }
        if (totalPaise < 0) {
            throw new IllegalArgumentException("totalPaise must be non-negative");
        }
        long base = totalPaise / count;
        long remainder = totalPaise % count;
        List<Long> shares = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            shares.add(i < remainder ? base + 1 : base);
        }
        return shares;
    }

    public static String formatInr(long paise) {
        long rupees = paise / 100;
        long rem = Math.abs(paise % 100);
        return rem == 0 ? "₹" + rupees : String.format("₹%d.%02d", rupees, rem);
    }
}
