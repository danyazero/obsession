package ua.danyazero.obsession.escape;

import java.util.Locale;
import java.util.Set;

public final class Urls {

    public static final String INVALID = "about:invalid";

    private Urls() { }

    public static String safe(String url) {
        return "javascript".equals(schemeOf(url)) ? INVALID : url;
    }

    private static String schemeOf(String url) {
        var scheme = new StringBuilder();
        for (int i = 0; i < url.length(); i++) {
            var c = url.charAt(i);
            if (c == '\t' || c == '\n' || c == '\r') continue;
            if (scheme.isEmpty() && c <= ' ') continue;
            if (c == ':') return scheme.isEmpty() ? null : scheme.toString().toLowerCase(Locale.ROOT);
            if (!isSchemeChar(c, scheme.isEmpty())) return null;

            scheme.append(c);
        }

        return null;
    }

    private static boolean isSchemeChar(char c, boolean first) {
        if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) return true;

        return !first && ((c >= '0' && c <= '9') || c == '+' || c == '-' || c == '.');
    }
}
