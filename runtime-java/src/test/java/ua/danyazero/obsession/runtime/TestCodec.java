package ua.danyazero.obsession.runtime;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@FunctionalInterface
interface TestCodec extends StateCodec {

    TestCodec JSON = (value, out) -> out.write(json(value).getBytes(StandardCharsets.UTF_8));

    @Override
    default ActionRequest read(InputStream in) {
        throw new UnsupportedOperationException("The test codec does not read requests");
    }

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
