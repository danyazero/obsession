package ua.danyazero.obsession.runtime;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;

public final class ActionIndex {

    public static final String FILE = "META-INF/obsession/actions.properties";

    private static final Pattern HASH = Pattern.compile("[a-z][a-z0-9]*");
    private static final Pattern CLASS = Pattern.compile("[\\p{L}_$][\\p{L}\\p{N}_$]*(\\.[\\p{L}_$][\\p{L}\\p{N}_$]*)*");

    private ActionIndex() { }

    public record Entry(String hash, String type) {

        public Entry {
            require("component hash", hash, HASH);
            require("action class", type, CLASS);
        }
    }

    public static String write(List<Entry> entries) {
        var out = new StringBuilder();
        entries.stream()
                .sorted(Comparator.comparing(Entry::hash))
                .forEach(entry -> out.append(entry.hash()).append('=').append(entry.type()).append('\n'));

        return out.toString();
    }

    public static List<Entry> read(String source, String content) {
        var properties = new Properties();
        try {
            properties.load(new StringReader(content));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The action index '" + source + "' is not a properties file: " + e.getMessage(), e);
        }

        return properties.stringPropertyNames().stream()
                .sorted()
                .map(hash -> entry(source, hash, properties.getProperty(hash)))
                .toList();
    }

    private static Entry entry(String source, String hash, String type) {
        try {
            return new Entry(hash, type);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The action index '" + source + "' has an invalid component '" + hash + "': " + e.getMessage(), e);
        }
    }

    private static void require(String field, String value, Pattern pattern) {
        if (value == null || !pattern.matcher(value).matches()) {
            throw new IllegalArgumentException("the " + field + " '" + value + "' is not valid");
        }
    }
}
