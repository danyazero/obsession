package ua.danyazero.obsession.api.list;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class ListSumsConformanceTest {

    private static final Fixture FIXTURE = fixture();

    static List<Arguments> intArguments = FIXTURE.ints().stream()
            .<Arguments>map(it -> argumentSet(it.name(), it.values(), it.sum()))
            .toList();

    static List<Arguments> doubleArguments = FIXTURE.doubles().stream()
            .<Arguments>map(it -> argumentSet(it.name(), it.values(), it.sum()))
            .toList();

    @ParameterizedTest
    @FieldSource("intArguments")
    void intSum_isTheSumOfALoopOverInt(List<Integer> values, int sum) {
        assertEquals(sum, ReactiveList.copyOf(values).sumOfInt(Integer::intValue));
    }

    @ParameterizedTest
    @FieldSource("doubleArguments")
    void doubleSum_isTheSumOfALoopOverDouble(List<String> values, String sum) {
        var numbers = values.stream().map(Double::valueOf).toList();

        assertEquals(sum, Double.toString(ReactiveList.copyOf(numbers).sumOfDouble(Double::doubleValue)));
    }

    private static Fixture fixture() {
        try (var in = ListSumsConformanceTest.class.getResourceAsStream("/conformance/list-sums.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture list-sums.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, Fixture.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Fixture(@com.fasterxml.jackson.annotation.JsonProperty("int") List<IntCase> ints,
                   @com.fasterxml.jackson.annotation.JsonProperty("double") List<DoubleCase> doubles) { }

    record IntCase(String name, List<Integer> values, int sum) { }

    record DoubleCase(String name, List<String> values, String sum) { }
}
