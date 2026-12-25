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
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class FormatFloatConformanceTest {

    static List<Arguments> formatFloatArguments = fixture("format-float.json");

    @ParameterizedTest
    @FieldSource("formatFloatArguments")
    void textOfAFloat_isTheTextThatJavaWrites(String input, String expected) {
        assertEquals(expected, Float.toString(Float.parseFloat(input)));
    }

    private static List<Arguments> fixture(String file) {
        try (var in = FormatFloatConformanceTest.class.getResourceAsStream("/conformance/" + file)) {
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

    record Case(String name, String input, String expected) { }
}
