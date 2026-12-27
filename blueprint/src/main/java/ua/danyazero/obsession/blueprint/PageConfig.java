package ua.danyazero.obsession.blueprint;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

public record PageConfig(
        String path,
        String title,
        String lang,
        List<PageParam> params
) {

    private static final Pattern PATH_PATTERN = Pattern.compile("/|(/[A-Za-z0-9._~-]+)+");

    public PageConfig {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(lang, "lang");
        params = List.copyOf(params);
    }

    public static boolean isPath(String path) {
        return PATH_PATTERN.matcher(path).matches()
                && !path.contains("/./") && !path.endsWith("/.")
                && !path.contains("/../") && !path.endsWith("/..");
    }
}
