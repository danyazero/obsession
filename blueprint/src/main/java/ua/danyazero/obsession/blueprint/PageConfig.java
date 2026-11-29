package ua.danyazero.obsession.blueprint;

import java.util.Objects;
import java.util.regex.Pattern;

public record PageConfig(
        String path,
        String title,
        String lang,
        String head
) {

    private static final Pattern PATH_PATTERN = Pattern.compile("/|(/[A-Za-z0-9._~-]+)+");

    public PageConfig {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(lang, "lang");
    }

    public boolean hasHead() {
        return head != null;
    }

    public static boolean isPath(String path) {
        return PATH_PATTERN.matcher(path).matches()
                && !path.contains("/./") && !path.endsWith("/.")
                && !path.contains("/../") && !path.endsWith("/..");
    }
}
