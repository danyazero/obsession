package ua.danyazero.obsession.runtime;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class TestCodec {

    static final StateCodec JSON = (value, out) -> out.write(json(value).getBytes(StandardCharsets.UTF_8));

    private TestCodec() { }

    static String json(Object value) {
        return switch (value) {
            case null -> "null";
            case String text -> '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
            case Number number -> number.toString();
            case Boolean bool -> bool.toString();
            case List<?> list -> list.stream()
                    .map(TestCodec::json)
                    .collect(Collectors.joining(",", "[", "]"));
            case Map<?, ?> map -> map.entrySet().stream()
                    .map(entry -> json(String.valueOf(entry.getKey())) + ":" + json(entry.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
            default -> throw new IllegalArgumentException("The test codec does not know " + value.getClass());
        };
    }
}
