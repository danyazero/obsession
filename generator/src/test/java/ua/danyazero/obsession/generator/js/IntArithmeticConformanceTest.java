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

public class IntArithmeticConformanceTest {

    static List<Arguments> intArithmeticArguments = fixture();

    @ParameterizedTest
    @FieldSource("intArithmeticArguments")
    void result_isTheIntThatJavaGives(String operator, int left, int right, int result) {
        var actual = switch (operator) {
            case "+" -> left + right;
            case "-" -> left - right;
            case "*" -> left * right;
            case "/" -> left / right;
            case "neg" -> -left;
            default -> throw new IllegalArgumentException("The fixture has an unknown operator " + operator);
        };

        assertEquals(result, actual);
    }

    private static List<Arguments> fixture() {
        try (var in = IntArithmeticConformanceTest.class.getResourceAsStream("/conformance/int-arithmetic.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture int-arithmetic.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.operator(), it.left(), it.right(), it.result()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, String operator, int left, int right, int result) { }
}
