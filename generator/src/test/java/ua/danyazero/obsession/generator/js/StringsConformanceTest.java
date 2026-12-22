package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class StringsConformanceTest {

    static List<Arguments> stringsArguments = fixture("strings.json");

    @ParameterizedTest
    @FieldSource("stringsArguments")
    void stringCall_hasTheResultThatJavaGives(String function, List<String> arguments, Object expected) {
        var value = arguments.getFirst();
        Object actual = switch (function) {
            case "trim" -> value.trim();
            case "strip" -> value.strip();
            case "isBlank" -> value.isBlank();
            case "toUpperCase" -> value.toUpperCase(Locale.ROOT);
            case "toLowerCase" -> value.toLowerCase(Locale.ROOT);
            case "equalsIgnoreCase" -> value.equalsIgnoreCase(arguments.get(1));
            default -> throw new IllegalArgumentException("The fixture has an unknown function " + function);
        };

        assertEquals(expected, actual);
    }

    private static List<Arguments> fixture(String file) {
        try (var in = StringsConformanceTest.class.getResourceAsStream("/conformance/" + file)) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture " + file + " is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.function(), it.arguments(), it.expected()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, String function, List<String> arguments, Object expected) { }
}
