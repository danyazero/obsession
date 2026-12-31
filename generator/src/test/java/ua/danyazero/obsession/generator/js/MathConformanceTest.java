package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import ua.danyazero.obsession.blueprint.StandardFunction;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class MathConformanceTest {

    static List<Arguments> mathArguments = fixture();

    @ParameterizedTest
    @FieldSource("mathArguments")
    void mathCall_isTheValueThatJavaGives(StandardFunction function, List<String> arguments, String expected) throws Exception {
        var types = function.parameters();
        var values = new Object[types.size()];
        for (int i = 0; i < values.length; i++) values[i] = number(types.get(i), arguments.get(i));

        var result = Math.class.getMethod(function.method(), types.toArray(Class<?>[]::new)).invoke(null, values);

        assertEquals(expected, result.toString());
    }

    private static Object number(Class<?> type, String text) {
        if (type == int.class) return Integer.valueOf(text);
        if (type == long.class) return Long.valueOf(text);

        return type == float.class ? (Object) Float.valueOf(text) : (Object) Double.valueOf(text);
    }

    private static List<Arguments> fixture() {
        try (var in = MathConformanceTest.class.getResourceAsStream("/conformance/math.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture math.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.function(), it.arguments(), it.expected()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Case(String name, StandardFunction function, List<String> arguments, String expected) { }
}
