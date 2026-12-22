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

public class IntDivisionConformanceTest {

    static List<Arguments> intDivisionArguments = fixture();

    @ParameterizedTest
    @FieldSource("intDivisionArguments")
    void quotient_isTheQuotientThatJavaGives_andDivisionByZeroThrows(int dividend, int divisor, Integer quotient) {
        if (quotient == null) {
            var thrown = assertThrows(ArithmeticException.class, () -> divide(dividend, divisor));
            assertEquals("/ by zero", thrown.getMessage());
            return;
        }

        assertEquals(quotient, divide(dividend, divisor));
    }

    private static int divide(int dividend, int divisor) {
        return dividend / divisor;
    }

    private static List<Arguments> fixture() {
        try (var in = IntDivisionConformanceTest.class.getResourceAsStream("/conformance/int-division.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture int-division.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.dividend(), it.divisor(), it.quotient()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, int dividend, int divisor, Integer quotient) { }
}
