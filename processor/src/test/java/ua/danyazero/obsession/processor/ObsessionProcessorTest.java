package ua.danyazero.obsession.processor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.HeadUnit;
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
                public ReactiveView render() { System.out.println(); return div(Text.of("x")); }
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
    void twoPagesWithOnePath_areBothReported() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/tasks")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(Text.of("home")); }
                }
                @ua.danyazero.obsession.api.Page(path = "/tasks")
                class Tasks implements ReactiveComponent {
                    public ReactiveView render() { return div(Text.of("tasks")); }
                }
                """);

        assertEquals(2, result.errors().size(), result.errors().toString());
        for (var error : result.errors()) {
            assertTrue(error.startsWith("OBS-PAGE-PATH-DUPLICATE: Pages 'Home' and 'Tasks' have the same path '/tasks'."), error);
        }
    }

    @Test
    void headComponent_isKeptAsAHeadUnit() {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.elements.HeadElements.*;
                class OpenGraph implements HeadComponent {
                    String title;
                    OpenGraph(String title) { this.title = title; }
                    public HeadView render() { return headOf(meta(it -> it.property("og:title").content(title))); }
                }
                """);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        assertInstanceOf(HeadUnit.class, processor.getUnits().get("OpenGraph"));
    }

    @Test
    void titleOfThePage_andATitleInHead_areReported() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.Head;
                import static ua.danyazero.obsession.api.elements.HeadElements.*;
                @ua.danyazero.obsession.api.Page(path = "/product", title = "Shop")
                class Product implements ReactiveComponent {
                    @Head HeadView head() { return headOf(title("Product")); }
                    public ReactiveView render() { return div(Text.of("product")); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-PAGE-TITLE-DUPLICATE: Page 'Product' has 2 titles."),
                result.errors().getFirst());
    }

    @Test
    void pageThatReadsTheStateOfItsSuperclass_isAnError_andGetsNoCode() {
        var result = Compilation.run(processor, HEADER + """
                class Base implements ReactiveComponent {
                    @State int value = 7;
                    public ReactiveView render() { return div(Text.of(value)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/child")
                class Child extends Base {
                    public ReactiveView render() { return div(a -> a.onClick(() -> value++), Text.of(value)); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-COMPONENT-EXTENDS-CLASS: Component 'Child' extends the class 'Base'."),
                result.errors().getFirst());
        assertEquals(Set.of("Child"), processor.getPoisoned());
        assertTrue(result.generatedSource("Child$$Page").isEmpty(), result.files().toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "abstract class Base implements ReactiveComponent { @State int value; }",
            "abstract class Base implements ReactiveComponent { public abstract ReactiveView render(); }",
            "abstract class Base implements HeadComponent { }",
            "interface Base extends ReactiveComponent { }",
            "class Base implements ReactiveComponent { }"
    })
    void componentWithoutItsOwnRender_isAnError_andDoesNotStopOthers(String base) {
        var result = Compilation.run(processor, HEADER + ROW + base);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-COMPONENT-RENDER-MISSING: Component 'Base' does not declare"),
                result.errors().getFirst());
        assertEquals(Set.of("Base"), processor.getPoisoned());
        assertEquals(Set.of("Row"), processor.getUnits().keySet());
    }

    @Test
    void streamOfViews_isAnError_thatNamesEach() {
        var result = Compilation.run(processor, HEADER + """
                class Names implements ReactiveComponent {
                    @State java.util.List<String> names;
                    public ReactiveView render() { return div(div(names.stream().map(name -> div(Text.of(name))).toList())); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-VIEW-CHILD-UNSUPPORTED:"), result.errors().getFirst());
        assertTrue(result.errors().getFirst().contains("names.each(name -> li(Text.of(name.get())))"), result.errors().getFirst());
        assertFalse(result.errors().getFirst().contains("stream()"), result.errors().getFirst());
    }

    @Test
    void localWithDollarInAHandler_isAnError_andThePageGetsNoCode() {
        var result = Compilation.run(processor, EMIT, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int done;
                    public ReactiveView render() {
                        return div(a -> a.onClick(() -> { int n$ = done + 1; done = n$; }), Text.of(done));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-COMPONENT-NAME-WITH-DOLLAR: The name 'n$' contains '$'."),
                result.errors().getFirst());
        assertTrue(processor.getPoisoned().contains("Home"));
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
    void emit_writesBlueprintAndMarker() {
        var result = Compilation.run(processor, EMIT, HEADER + ROW + PAGE);

        assertTrue(result.errors().isEmpty(), result.errors().toString());

        var json = result.resource("Page.obsession.json").orElseThrow();
        assertEquals(BlueprintCodec.decode(json.getBytes(StandardCharsets.UTF_8)), processor.getUnits().get("Page"));

        var marker = result.generatedSource("Page$$Blueprint").orElseThrow();
        assertTrue(marker.contains("@ua.danyazero.obsession.api.BlueprintHash(\""), marker);
        assertTrue(marker.contains("final class Page$$Blueprint"), marker);
    }

    @Test
    void emit_isOffByDefault() {
        var result = Compilation.run(processor, HEADER + ROW + PAGE);

        assertTrue(result.resource("Page.obsession.json").isEmpty());
        assertTrue(result.generatedSource("Page$$Blueprint").isEmpty());
    }

    @Test
    void emit_putsMarkerInThePackageOfTheComponent() {
        var component = "package app.ui;\n" + HEADER + """
                class Card implements StaticComponent {
                    public StaticView render() { return StaticElements.p(Text.of("card")); }
                }
                """;

        var result = Compilation.run(processor, EMIT, component);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        assertTrue(result.resource("app/ui/Card.obsession.json").isPresent());
        assertTrue(result.generatedSource("app.ui.Card$$Blueprint").orElseThrow().startsWith("package app.ui;"));
    }

    @Test
    void marker_hashChangesWithTheBlueprint() {
        var first = Compilation.run(new ObsessionProcessor(), EMIT, HEADER + ROW);
        var second = Compilation.run(new ObsessionProcessor(), EMIT, HEADER + ROW.replace("\"row\"", "\"other\""));

        assertNotEquals(first.generatedSource("Row$$Blueprint").orElseThrow(), second.generatedSource("Row$$Blueprint").orElseThrow());
    }

    @Test
    void marker_hashIsStableForTheSameSource() {
        var first = Compilation.run(new ObsessionProcessor(), EMIT, HEADER + ROW);
        var second = Compilation.run(new ObsessionProcessor(), EMIT, HEADER + ROW);

        assertEquals(first.generatedSource("Row$$Blueprint"), second.generatedSource("Row$$Blueprint"));
    }

    @Test
    void emit_skipsBrokenComponents() {
        var result = Compilation.run(processor, EMIT, HEADER + ROW + BROKEN);

        assertTrue(result.resource("Broken.obsession.json").isEmpty());
        assertTrue(result.generatedSource("Broken$$Blueprint").isEmpty());
        assertTrue(result.resource("Row.obsession.json").isPresent());
    }

    @Test
    void dump_printsTheBlueprintAsANote() {
        var result = Compilation.run(processor, List.of("-Aobsession.dump=true"), HEADER + ROW);

        assertTrue(result.notes().stream().anyMatch(it -> it.contains("\"qualifiedName\":\"Row\"")),
                result.notes().toString());
        assertTrue(result.resource("Row.obsession.json").isEmpty());
    }

    @Test
    void marker_hashIgnoresPositions() {
        var first = Compilation.run(new ObsessionProcessor(), EMIT, HEADER + ROW);
        var second = Compilation.run(new ObsessionProcessor(), EMIT, HEADER + "\n\n\n" + ROW);

        assertEquals(first.generatedSource("Row$$Blueprint"), second.generatedSource("Row$$Blueprint"));
        assertNotEquals(first.resource("Row.obsession.json"), second.resource("Row.obsession.json"));
    }

}
