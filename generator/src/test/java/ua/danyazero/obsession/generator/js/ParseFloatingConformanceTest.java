package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class ParseFloatingConformanceTest {

    static List<Arguments> parseArguments = fixture();

    @ParameterizedTest
    @FieldSource("parseArguments")
    void text_isTheNumberThatJavaReads_orThrows(String text, String asDouble, String asFloat) {
        var expectedDouble = asDouble == null ? null : Double.valueOf(asDouble);
        var expectedFloat = asFloat == null ? null : Float.valueOf(asFloat);

        assertParsed(expectedDouble, text, Double::parseDouble);
        assertParsed(expectedDouble, text, Double::valueOf);
        assertParsed(expectedFloat, text, Float::parseFloat);
        assertParsed(expectedFloat, text, Float::valueOf);
    }

    private static <T> void assertParsed(T expected, String text, Function<String, T> parse) {
        if (expected == null) {
            assertThrows(NumberFormatException.class, () -> parse.apply(text));
            return;
        }

        assertEquals(expected, parse.apply(text));
    }

    private static List<Arguments> fixture() {
        try (var in = ParseFloatingConformanceTest.class.getResourceAsStream("/conformance/parse-floating.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture parse-floating.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.text(), it.asDouble(), it.asFloat()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, String text, String asDouble, String asFloat) { }
}
