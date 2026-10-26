package ua.danyazero.obsession.processor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;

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

    private static final List<String> EMIT = List.of("-Aobsession.emit=true");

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

    @Test
    void emit_writesBlueprint() {
        var result = Compilation.run(processor, EMIT, HEADER + ROW + PAGE);

        assertTrue(result.errors().isEmpty(), result.errors().toString());

        var json = result.resource("META-INF/obsession/Page.json").orElseThrow();
        assertEquals(BlueprintCodec.decode(json.getBytes(StandardCharsets.UTF_8)), processor.getUnits().get("Page"));
    }

    @Test
    void emit_isOffByDefault() {
        var result = Compilation.run(processor, HEADER + ROW + PAGE);

        assertTrue(result.resource("META-INF/obsession/Page.json").isEmpty());
    }

    @Test
    void emit_skipsBrokenComponents() {
        var result = Compilation.run(processor, EMIT, HEADER + ROW + BROKEN);

        assertTrue(result.resource("META-INF/obsession/Broken.json").isEmpty());
        assertTrue(result.resource("META-INF/obsession/Row.json").isPresent());
    }

    @Test
    void dump_printsTheBlueprintAsANote() {
        var result = Compilation.run(processor, List.of("-Aobsession.dump=true"), HEADER + ROW);

        assertTrue(result.notes().stream().anyMatch(it -> it.contains("\"qualifiedName\":\"Row\"")),
                result.notes().toString());
        assertTrue(result.resource("META-INF/obsession/Row.json").isEmpty());
    }

}
