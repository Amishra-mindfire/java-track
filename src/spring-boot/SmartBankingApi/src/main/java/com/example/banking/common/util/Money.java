package com.example.banking.common.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Formats rupee amounts for messages, e.g. {@code ₹2,000.00}.
 */
public final class Money {

    private static final Locale INDIA = Locale.forLanguageTag("en-IN");

    private Money() {
        // static helpers only
    }

    /**
     * @param amount amount in rupees
     * @return the amount with the rupee sign, thousands separators and two decimals
     */
    public static String format(BigDecimal amount) {
        // NumberFormat is not thread-safe, so a new one is created per call instead of sharing one.
        return NumberFormat.getCurrencyInstance(INDIA).format(amount);
    }
}
