package ua.danyazero.obsession.analyzer;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;

import javax.lang.model.util.ElementFilter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrossingValuesTest {

    private static final String TYPES = """
            import java.time.*;
            import java.util.*;
            import ua.danyazero.obsession.api.component.StaticComponent;
            import ua.danyazero.obsession.api.list.ReactiveList;
            import ua.danyazero.obsession.api.view.StaticView;
            enum Status { NEW }
            record Task(int id, String title, Status status, List<String> tags) { }
            record Meeting(String title, Instant start) { }
            record Tree(String name, List<Tree> children) { }
            record Pair<A, B>(A first, List<B> others) { }
            record Holder(Object value) { }
            record Nested(Task task, Holder holder) { }
            record Badge(String label) implements StaticComponent { public StaticView render() { return null; } }
            class Plain { int id; }
            """;

    @ParameterizedTest
    @ValueSource(strings = {
            "String", "int", "char", "Long", "boolean", "Status", "LocalDate", "LocalTime", "LocalDateTime", "Instant",
            "Task", "Meeting", "List<LocalDate>", "Tree", "List<Task>", "List<List<String>>", "List<? extends Task>", "ReactiveList<Task>", "Pair<Task, String>"
    })
    void valueOfThisType_canCross(String type) throws Exception {
        assertTrue(contains(type));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Object", "Plain", "Holder", "Nested", "Badge", "Runnable", "int[]", "Map<String, String>", "Set<String>", "Optional<String>",
            "ZonedDateTime", "List", "List<?>", "List<? super Task>", "List<Plain>", "ReactiveList<Holder>", "Pair<Task, Object>", "Pair"
    })
    void valueOfThisType_cannotCross(String type) throws Exception {
        assertFalse(contains(type));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Missing", "List<Missing>"})
    void unknownType_isLeftToJavac(String type) throws Exception {
        assertTrue(contains(type));
    }

    private static boolean contains(String type) throws Exception {
        var fx = JavacFixture.compile(TYPES + "class T { " + type + " field; }");
        var field = ElementFilter.fieldsIn(fx.elements.getTypeElement("T").getEnclosedElements()).getFirst();

        return new CrossingValues(fx.javac).contains(field.asType());
    }
}
