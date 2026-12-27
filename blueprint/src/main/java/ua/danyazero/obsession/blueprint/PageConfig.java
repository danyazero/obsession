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

    private static final Pattern PATH_PATTERN = Pattern.compile("/|(/([A-Za-z0-9._~-]+|\\{[A-Za-z_][A-Za-z0-9_]*}))+");
    private static final Pattern PARAM_PATTERN = Pattern.compile("\\{([A-Za-z_][A-Za-z0-9_]*)}");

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

    public static List<String> pathParams(String path) {
        return PARAM_PATTERN.matcher(path).results()
                .map(it -> it.group(1))
                .toList();
    }

    public static String route(String path) {
        return PARAM_PATTERN.matcher(path).replaceAll("{}");
    }
}
