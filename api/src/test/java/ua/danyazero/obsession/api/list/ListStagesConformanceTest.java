package ua.danyazero.obsession.api.list;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class ListStagesConformanceTest {

    record Row(int id, String title, Double score, Boolean done, LocalDate day, LocalDateTime time, Instant at) { }

    record Case(String name, List<Row> items, List<Map<String, Object>> stages, List<Integer> expected) { }

    static List<Arguments> stagesArguments = fixture();

    @ParameterizedTest
    @FieldSource("stagesArguments")
    void stagesOfAList(List<Row> items, List<Map<String, Object>> stages, List<Integer> expected) {
        var list = ReactiveList.copyOf(items);
        for (var stage : stages) {
            list = apply(list, stage);
        }

        assertEquals(expected, list.toList().stream().map(Row::id).toList());
    }

    private static ReactiveList<Row> apply(ReactiveList<Row> list, Map<String, Object> stage) {
        if (stage.containsKey("reversed")) return list.reversed();
        if ("done".equals(stage.get("where"))) return list.where(row -> Boolean.TRUE.equals(row.done()));

        return switch (String.valueOf(stage.get("sortedBy"))) {
            case "title" -> list.sortedBy(Row::title);
            case "score" -> list.sortedBy(Row::score);
            case "done" -> list.sortedBy(Row::done);
            case "day" -> list.sortedBy(Row::day);
            case "time" -> list.sortedBy(Row::time);
            case "at" -> list.sortedBy(Row::at);
            default -> throw new IllegalArgumentException("The fixture has a stage that the test does not know: " + stage);
        };
    }

    private static List<Arguments> fixture() {
        try (var in = ListStagesConformanceTest.class.getResourceAsStream("/conformance/list-stages.json")) {
            if (in == null) {
                throw new IllegalStateException("The conformance fixture list-stages.json is not on the test classpath");
            }

            return new JsonMapper().readValue(in, new TypeReference<List<Case>>() { }).stream()
                    .<Arguments>map(it -> argumentSet(it.name(), it.items(), it.stages(), it.expected()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
