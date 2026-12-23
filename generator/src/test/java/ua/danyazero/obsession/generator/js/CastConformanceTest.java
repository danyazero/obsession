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
            .<Arguments>map(it -> argumentSet(it.name(), it.value(), it.asInt(), it.asLong(), it.asShort(), it.asByte()))
            .toList();

    static List<Arguments> fromLongArguments = FIXTURE.fromLong().stream()
            .<Arguments>map(it -> argumentSet(it.name(), it.value(), it.asInt(), it.asShort(), it.asByte()))
            .toList();

    @ParameterizedTest
    @FieldSource("fromDoubleArguments")
    void castOfADouble_isTheValueThatJavaGives(String value, int asInt, long asLong, short asShort, byte asByte) {
        var number = Double.parseDouble(value);

        assertEquals(asInt, (int) number);
        assertEquals(asLong, (long) number);
        assertEquals(asShort, (short) number);
        assertEquals(asByte, (byte) number);
    }

    @ParameterizedTest
    @FieldSource("fromLongArguments")
    void castOfALong_isTheValueThatJavaGives(long value, int asInt, short asShort, byte asByte) {
        assertEquals(asInt, (int) value);
        assertEquals(asShort, (short) value);
        assertEquals(asByte, (byte) value);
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

    record FromDouble(String name, String value, int asInt, long asLong, short asShort, byte asByte) { }

    record FromLong(String name, long value, int asInt, short asShort, byte asByte) { }
}
