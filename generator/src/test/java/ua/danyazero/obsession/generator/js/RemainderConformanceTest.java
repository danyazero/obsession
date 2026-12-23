package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class RemainderConformanceTest {

    private static final Fixture FIXTURE = fixture();

    static List<Arguments> integralArguments = FIXTURE.integral().stream()
            .<Arguments>map(it -> argumentSet(it.name(), it.dividend(), it.divisor(), it.remainder()))
            .toList();

    static List<Arguments> floatingArguments = FIXTURE.floating().stream()
            .<Arguments>map(it -> argumentSet(it.name(), it.dividend(), it.divisor(), it.remainder()))
            .toList();

    @ParameterizedTest
    @FieldSource("integralArguments")
    void remainderOfALong_isTheRemainderThatJavaGives_andRemainderByZeroThrows(long dividend, long divisor, Long remainder) {
        if (remainder == null) {
            var thrown = assertThrows(ArithmeticException.class, () -> remainder(dividend, divisor));
            assertEquals("/ by zero", thrown.getMessage());
            return;
        }

        assertEquals(remainder, remainder(dividend, divisor));
    }

    @ParameterizedTest
    @FieldSource("integralArguments")
    void remainderOfAnInt_isTheRemainderOfTheLong(long dividend, long divisor, Long remainder) {
        if (remainder == null || dividend != (int) dividend || divisor != (int) divisor) return;

        assertEquals(remainder, (long) remainder((int) dividend, (int) divisor));
    }

    @ParameterizedTest
    @FieldSource("floatingArguments")
    void remainderOfADouble_isTheRemainderThatJavaGives(String dividend, String divisor, String remainder) {
        assertEquals(remainder, Double.toString(Double.parseDouble(dividend) % Double.parseDouble(divisor)));
    }

    private static long remainder(long dividend, long divisor) {
        return dividend % divisor;
    }

    private static int remainder(int dividend, int divisor) {
        return dividend % divisor;
    }

    private static Fixture fixture() {
        try (var in = RemainderConformanceTest.class.getResourceAsStream("/conformance/remainder.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture remainder.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, Fixture.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Fixture(List<Integral> integral, List<Floating> floating) { }

    record Integral(String name, long dividend, long divisor, Long remainder) { }

    record Floating(String name, String dividend, String divisor, String remainder) { }
}
