package ua.danyazero.obsession.processor;

import java.util.Set;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.blueprint.ComponentUnit;

import static org.junit.jupiter.api.Assertions.*;

public class ObsessionProcessorTest {
    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.elements.StaticElements;
            import ua.danyazero.obsession.api.view.*;
            """;

    private static final String ROW = """
            class Row implements StaticComponent {
                public StaticView render() { return StaticElements.p(Text.of("row")); }
            }
            """;

    private static final String PAGE = """
            class Page implements ReactiveComponent {
                @State int done;
                public ReactiveView render() { return div(a -> a.onClick(() -> done++), new Row(), Text.of(done)); }
            }
            """;

    private static final String BROKEN = """
            class Broken implements ReactiveComponent {
                public ReactiveView render() { int x = 1; return div(Text.of(x)); }
            }
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void component_isKeptAsUnit() {
        var result = Compilation.run(processor, HEADER + ROW + PAGE);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        assertEquals(Set.of("Page", "Row"), processor.getUnits().keySet());
        assertInstanceOf(ComponentUnit.class, processor.getUnits().get("Page"));
        assertTrue(processor.getPoisoned().isEmpty());
    }

    @Test
    void classThatIsNotAComponent_isIgnored() {
        Compilation.run(processor, "class Plain { }");

        assertTrue(processor.getUnits().isEmpty());
        assertTrue(processor.getPoisoned().isEmpty());
    }

    @Test
    void brokenComponent_isPoisoned_andDoesNotStopOthers() {
        var result = Compilation.run(processor, HEADER + ROW + PAGE + BROKEN);

        assertEquals(Set.of("Broken"), processor.getPoisoned());
        assertEquals(Set.of("Page", "Row"), processor.getUnits().keySet());
        assertFalse(result.errors().isEmpty());
    }

    @Test
    void unitsFromSeveralFiles_areCollectedTogether() {
        Compilation.run(processor, HEADER + ROW, HEADER + PAGE);

        assertEquals(Set.of("Page", "Row"), processor.getUnits().keySet());
    }

}
