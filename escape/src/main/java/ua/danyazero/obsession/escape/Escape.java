package ua.danyazero.obsession.escape;

import java.io.IOException;

public final class Escape {
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private Escape() { }

    public static void text(CharSequence value, Appendable out) throws IOException {
        int start = 0;
        for (int i = 0; i < value.length(); i++) {
            var replacement = switch (value.charAt(i)) {
                case '&' -> "&amp;";
                case '<' -> "&lt;";
                default -> null;
            };
            if (replacement == null) continue;

            out.append(value, start, i).append(replacement);
            start = i + 1;
        }
        out.append(value, start, value.length());
    }

    public static void attribute(CharSequence value, Appendable out) throws IOException {
        int start = 0;
        for (int i = 0; i < value.length(); i++) {
            var replacement = switch (value.charAt(i)) {
                case '&' -> "&amp;";
                case '"' -> "&quot;";
                case '<' -> "&lt;";
                default -> null;
            };
            if (replacement == null) continue;

            out.append(value, start, i).append(replacement);
            start = i + 1;
        }
        out.append(value, start, value.length());
    }

    public static void style(CharSequence value, Appendable out) throws IOException {
        for (int i = 0; i < value.length(); i++) {
            var c = value.charAt(i);
            if (c == ';' || c == '{' || c == '}' || (c == '<' && i + 1 < value.length() && value.charAt(i + 1) == '/')) {
                throw new IllegalArgumentException("The value of a style variable must not contain ';', '{', '}' or '</': " + value);
            }
        }
        attribute(value, out);
    }

    public static void key(CharSequence key, Appendable out) throws IOException {
        for (int i = 0; i < key.length(); i++) {
            var c = key.charAt(i);
            if (isSafeInKey(c)) {
                out.append(c);
            } else {
                out.append('~').append(HEX[c >> 12 & 0xF]).append(HEX[c >> 8 & 0xF]).append(HEX[c >> 4 & 0xF]).append(HEX[c & 0xF]);
            }
        }
    }

    public static void json(CharSequence json, Appendable out) throws IOException {
        int start = 0;
        for (int i = 0; i < json.length(); i++) {
            if (json.charAt(i) != '<') continue;

            out.append(json, start, i).append("\\u003c");
            start = i + 1;
        }
        out.append(json, start, json.length());
    }

    private static boolean isSafeInKey(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == ':';
    }
}
