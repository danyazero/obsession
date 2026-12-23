package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class CastConformanceTest {

    private static final Fixture FIXTURE = fixture();

    static List<Arguments> fromDoubleArguments = FIXTURE.fromDouble().stream()
            .<Arguments>map(it -> argumentSet(it.name(), it.value(), it.asInt(), it.asLong()))
            .toList();

    static List<Arguments> fromLongArguments = FIXTURE.fromLong().stream()
            .<Arguments>map(it -> argumentSet(it.name(), it.value(), it.asInt()))
            .toList();

    @ParameterizedTest
    @FieldSource("fromDoubleArguments")
    void castOfADouble_isTheValueThatJavaGives(String value, int asInt, long asLong) {
        var number = Double.parseDouble(value);

        assertEquals(asInt, (int) number);
        assertEquals(asLong, (long) number);
    }

    @ParameterizedTest
    @FieldSource("fromLongArguments")
    void intCastOfALong_isTheValueThatJavaGives(long value, int asInt) {
        assertEquals(asInt, (int) value);
    }

    private static Fixture fixture() {
        try (var in = CastConformanceTest.class.getResourceAsStream("/conformance/casts.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture casts.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, Fixture.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Fixture(List<FromDouble> fromDouble, List<FromLong> fromLong) { }

    record FromDouble(String name, String value, int asInt, long asLong) { }

    record FromLong(String name, long value, int asInt) { }
}
