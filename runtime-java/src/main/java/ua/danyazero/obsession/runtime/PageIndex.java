package ua.danyazero.obsession.runtime;

import java.util.*;

public final class PageIndex {

    public static final String FILE = "META-INF/obsession/pages";

    private static final String NONE = "-";
    private static final String DELIMITER = ", ";

    private PageIndex() { }

    public static String write(List<PageEntry> entries) {
        var out = new StringBuilder();
        entries.stream()
                .sorted(Comparator.comparing(PageEntry::path))
                .forEach(entry -> print(out, entry));

        return out.toString();
    }

    private static void print(StringBuilder out, PageEntry entry) {
        out.append("- path: ").append(entry.path()).append('\n');
        out.append("  page: ").append(entry.page()).append('\n');
        out.append("  shell: ").append(entry.shell()).append('\n');
        out.append("  bundle: ").append(entry.bundle()).append('\n');
        out.append("  runtime: ").append(entry.runtime()).append('\n');
        out.append("  modules: ").append(entry.modules().isEmpty() ? NONE : String.join(DELIMITER, entry.modules())).append('\n');
        out.append("  stylesheet: ").append(entry.stylesheet() == null ? NONE : entry.stylesheet()).append('\n');
    }

    public static List<PageEntry> read(String source, String content) {
        var entries = new ArrayList<PageEntry>();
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

    private static PageEntry entry(String source, Map<String, String> fields) {
        for (var field : List.of("path", "page", "shell", "bundle", "runtime", "modules", "stylesheet")) {
            if (!fields.containsKey(field)) throw invalid(source, "the item has no field '" + field + "'");
        }

        var modules = fields.get("modules");
        var stylesheet = fields.get("stylesheet");
        try {
            return new PageEntry(
                    fields.get("path"), fields.get("page"), fields.get("shell"),
                    fields.get("bundle"), fields.get("runtime"),
                    modules.equals(NONE) ? List.of() : List.of(modules.split(DELIMITER)),
                    stylesheet.equals(NONE) ? null : stylesheet);
        } catch (IllegalArgumentException e) {
            throw invalid(source, e.getMessage());
        }
    }

    private static IllegalArgumentException invalid(String source, String message) {
        return new IllegalArgumentException("The page index '" + source + "' has an invalid item: " + message);
    }
}
