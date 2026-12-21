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

public class FormatDoubleConformanceTest {

    static List<Arguments> formatDoubleArguments = fixture("format-double.json");

    @ParameterizedTest
    @FieldSource("formatDoubleArguments")
    void textOfADouble_isTheTextThatJavaWrites(String input, String expected) {
        assertEquals(expected, Double.toString(Double.parseDouble(input)));
    }

    private static List<Arguments> fixture(String file) {
        try (var in = FormatDoubleConformanceTest.class.getResourceAsStream("/conformance/" + file)) {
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
