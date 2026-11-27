package ua.danyazero.obsession.escape;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class ConformanceTest {

    static List<Arguments> escapeTextArguments = fixture("escape-text.json");

    @ParameterizedTest
    @FieldSource("escapeTextArguments")
    void textEscape(String input, String expected) throws IOException {
        var out = new StringBuilder();
        Escape.text(input, out);

        assertEquals(expected, out.toString());
    }

    static List<Arguments> escapeKeyArguments = fixture("escape-key.json");

    @ParameterizedTest
    @FieldSource("escapeKeyArguments")
    void keyEscape(String input, String expected) throws IOException {
        var out = new StringBuilder();
        Escape.key(input, out);

        assertEquals(expected, out.toString());
    }

    static List<Arguments> keysArguments = fixture("keys.json");

    @ParameterizedTest
    @FieldSource("keysArguments")
    void keysOfOneList(List<Object> input, List<String> expected) {
        var keys = new Keys();

        assertEquals(expected, input.stream().map(keys::next).toList());
    }

    static List<Arguments> safeUrlArguments = fixture("safe-url.json");

    @ParameterizedTest
    @FieldSource("safeUrlArguments")
    void safeUrl(String input, String expected) {
        assertEquals(expected, Urls.safe(input));
    }

    private static List<Arguments> fixture(String file) {
        try (var in = ConformanceTest.class.getResourceAsStream("/conformance/" + file)) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture " + file + " is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.input(), it.expected()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, Object input, Object expected) { }
}
