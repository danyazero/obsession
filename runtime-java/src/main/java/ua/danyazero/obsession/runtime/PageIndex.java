package ua.danyazero.obsession.runtime;

import java.util.*;
import java.util.regex.Pattern;

public final class PageIndex {

    public static final String FILE = "META-INF/obsession/pages";

    private static final String NONE = "-";
    private static final Pattern PATH = Pattern.compile("/[A-Za-z0-9._~/{}-]*");
    private static final Pattern CLASS = Pattern.compile("[\\p{L}_$][\\p{L}\\p{N}_$]*(\\.[\\p{L}_$][\\p{L}\\p{N}_$]*)*");
    private static final Pattern FILE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    private PageIndex() { }

    public record Entry(
            String path,
            String page,
            String shell,
            String bundle,
            String runtime,
            String stylesheet
    ) {

        public Entry {
            require("path", path, PATH);
            require("page", page, CLASS);
            require("shell", shell, CLASS);
            require("bundle", bundle, FILE_NAME);
            require("runtime", runtime, FILE_NAME);
            if (stylesheet != null) require("stylesheet", stylesheet, FILE_NAME);
        }

        private void entry(StringBuilder out) {
            out.append("- path: ").append(path).append('\n');
            out.append("  page: ").append(page).append('\n');
            out.append("  shell: ").append(shell).append('\n');
            out.append("  bundle: ").append(bundle).append('\n');
            out.append("  runtime: ").append(runtime).append('\n');
            out.append("  stylesheet: ").append(stylesheet == null ? NONE : stylesheet).append('\n');
        }
    }

    public static String write(List<Entry> entries) {
        var out = new StringBuilder();
        entries.stream()
                .sorted(Comparator.comparing(Entry::path))
                .forEach(entry -> entry.entry(out));

        return out.toString();
    }

    public static List<Entry> read(String source, String content) {
        var entries = new ArrayList<Entry>();
        var fields = new HashMap<String, String>();

        var lines = content.split("\n");
        for (int i = 0; i < lines.length; i++) {
            var line = lines[i];
            if (line.isBlank()) continue;

            if (line.startsWith("- ")) {
                if (!fields.isEmpty()) entries.add(entry(source, fields));
                fields.clear();
                line = line.substring(2);
            } else {
                line = line.strip();
            }

            var colon = line.indexOf(':');
            if (colon < 0) {
                throw invalid(source, "the line has no colon");
            }

            var field = line.substring(0, colon).strip();
            if (fields.put(field, line.substring(colon + 1).strip()) != null) {
                throw invalid(source, "the field '" + field + "' is repeated");
            }
        }
        if (!fields.isEmpty()) entries.add(entry(source, fields));

        return List.copyOf(entries);
    }

    private static Entry entry(String source, Map<String, String> fields) {
        for (var field : List.of("path", "page", "shell", "bundle", "runtime", "stylesheet")) {
            if (!fields.containsKey(field)) throw invalid(source, "the item has no field '" + field + "'");
        }

        var stylesheet = fields.get("stylesheet");
        try {
            return new Entry(
                    fields.get("path"), fields.get("page"), fields.get("shell"),
                    fields.get("bundle"), fields.get("runtime"),
                    stylesheet.equals(NONE) ? null : stylesheet);
        } catch (IllegalArgumentException e) {
            throw invalid(source, e.getMessage());
        }
    }

    private static IllegalArgumentException invalid(String source, String message) {
        return new IllegalArgumentException("The page index '" + source + "' has an invalid item: " + message);
    }

    private static void require(String field, String value, Pattern pattern) {
        if (value == null || !pattern.matcher(value).matches()) {
            throw new IllegalArgumentException("the " + field + " '" + value + "' is not valid");
        }
    }
}
