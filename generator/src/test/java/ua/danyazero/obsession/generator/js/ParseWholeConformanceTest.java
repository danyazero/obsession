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

public class ParseWholeConformanceTest {

    static List<Arguments> parseArguments = fixture();

    @ParameterizedTest
    @FieldSource("parseArguments")
    void text_isTheNumberThatJavaReads_orThrows(String text, Byte asByte, Short asShort, Integer asInt, Long asLong) {
        assertParsed(asByte, text, Byte::parseByte);
        assertParsed(asByte, text, Byte::valueOf);
        assertParsed(asShort, text, Short::parseShort);
        assertParsed(asShort, text, Short::valueOf);
        assertParsed(asInt, text, Integer::parseInt);
        assertParsed(asInt, text, Integer::valueOf);
        assertParsed(asLong, text, Long::parseLong);
        assertParsed(asLong, text, Long::valueOf);
    }

    private static <T> void assertParsed(T expected, String text, Function<String, T> parse) {
        if (expected == null) {
            assertThrows(NumberFormatException.class, () -> parse.apply(text));
            return;
        }

        assertEquals(expected, parse.apply(text));
    }

    private static List<Arguments> fixture() {
        try (var in = ParseWholeConformanceTest.class.getResourceAsStream("/conformance/parse-whole.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture parse-whole.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.text(), it.asByte(), it.asShort(), it.asInt(), it.asLong()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, String text, Byte asByte, Short asShort, Integer asInt, Long asLong) { }
}
