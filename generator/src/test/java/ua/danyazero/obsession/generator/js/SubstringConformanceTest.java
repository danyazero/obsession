package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class SubstringConformanceTest {

    static List<Arguments> substringArguments = fixture();

    @ParameterizedTest
    @FieldSource("substringArguments")
    void substring_isThePartThatJavaGives_andAnIndexOutsideTheTextThrows(String text, int begin, Integer end, String expected, String error) {
        if (error != null) {
            var thrown = assertThrows(StringIndexOutOfBoundsException.class, () -> substring(text, begin, end));
            assertEquals(error, thrown.getMessage());
            return;
        }

        assertEquals(expected, substring(text, begin, end));
    }

    private static String substring(String text, int begin, Integer end) {
        return end == null ? text.substring(begin) : text.substring(begin, end);
    }

    private static List<Arguments> fixture() {
        try (var in = SubstringConformanceTest.class.getResourceAsStream("/conformance/substring.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture substring.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.text(), it.begin(), it.end(), it.expected(), it.error()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, String text, int begin, Integer end, String expected, String error) { }
}
