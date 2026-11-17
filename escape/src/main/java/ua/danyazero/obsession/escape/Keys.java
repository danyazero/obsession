package ua.danyazero.obsession.escape;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

public final class Keys {

    private final Map<String, Integer> seen = new HashMap<>();

    public String next(Object key) {
        var escaped = new StringBuilder();
        try {
            Escape.key(String.valueOf(key), escaped);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        int repeat = seen.merge(escaped.toString(), 1, Integer::sum) - 1;
        if (repeat > 0) escaped.append('-').append(repeat);

        return escaped.toString();
    }
}
