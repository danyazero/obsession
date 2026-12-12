package ua.danyazero.obsession.escape;

import java.math.BigDecimal;

public final class KeyText {
    private static final long SAFE_INTEGER = 1L << 53;

    private KeyText() {
    }

    public static String of(Object key) {
        return switch (key) {
            case null -> "null";
            case Integer value -> Integer.toString(value);
            case Short value -> Integer.toString(value);
            case Byte value -> Integer.toString(value);
            case Long value when -SAFE_INTEGER <= value && value <= SAFE_INTEGER -> Long.toString(value);
            case Float value -> number(Double.parseDouble(value.toString()));
            case Number value -> number(value.doubleValue());
            default -> key.toString();
        };
    }

    static String number(double value) {
        if (Double.isNaN(value)) return "NaN";
        if (Double.isInfinite(value)) return value > 0 ? "Infinity" : "-Infinity";
        if (value == 0) return "0";

        var decimal = new BigDecimal(Double.toString(Math.abs(value))).stripTrailingZeros();
        var digits = decimal.unscaledValue().toString();
        int k = digits.length();
        int n = k - decimal.scale();
        var text = new StringBuilder(value < 0 ? "-" : "");
        if (k <= n && n <= 21) {
            text.append(digits).repeat("0", n - k);
        } else if (0 < n && n <= 21) {
            text.append(digits, 0, n).append('.').append(digits, n, k);
        } else if (-6 < n && n <= 0) {
            text.append("0.").repeat("0", -n).append(digits);
        } else {
            text.append(digits.charAt(0));
            if (k > 1) text.append('.').append(digits, 1, k);
            text.append('e').append(n > 0 ? '+' : '-').append(Math.abs(n - 1));
        }

        return text.toString();
    }
}
