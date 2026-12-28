package ua.danyazero.obsession.processor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

    private static final String SAVER = HEADER + """
            import ua.danyazero.obsession.api.query.Query;
            record Draft(String title, int count) { }
            interface Saver { String save(String text); String save(Draft draft); }
            class Editor implements ReactiveComponent {
                @State String text;
                %s
                public ReactiveView render() { return div(a -> a.onClick(this::go), Text.of(text)); }
            }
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
    void twoPagesWithOneRoute_andDifferentNamesOfTheirParams_areBothReported() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/tasks/{id}")
                class Home implements ReactiveComponent {
                    Home(long id) { }
                    public ReactiveView render() { return div(Text.of("home")); }
                }
                @ua.danyazero.obsession.api.Page(path = "/tasks/{key}")
                class Tasks implements ReactiveComponent {
                    Tasks(String key) { }
                    public ReactiveView render() { return div(Text.of("tasks")); }
                }
                """);

        assertEquals(2, result.errors().size(), result.errors().toString());
        for (var error : result.errors()) {
            assertTrue(error.startsWith("OBS-PAGE-PATH-DUPLICATE: Pages 'Home' and 'Tasks' have the same path '/tasks/{key}'."), error);
        }
    }

    @Test
    void notRequiredParamOfAPrimitiveType_isReported_atTheParameter() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/tasks")
                class Tasks implements ReactiveComponent {
                    Tasks(@ua.danyazero.obsession.api.NotRequired int page) { }
                    public ReactiveView render() { return div(Text.of("tasks")); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-PAGE-PARAM-NOT-REQUIRED-PRIMITIVE: Parameter 'page' of page 'Tasks'"),
                result.errors().getFirst());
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

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "private record Item(int id) { } | Home.Item",
            "private enum Mode { ON } | Home.Mode",
            "private static class Theme { } | Home.Theme",
            "private interface Shape { } | Home.Shape",
            "static class Model { private record Item(int id) { } } | Home.Model.Item"
    })
    void privateTypeInAComponent_isReportedAtTheType(String declaration, String type) {
        var result = Compilation.run(processor, HEADER + """
                class Home implements ReactiveComponent {
                    %s
                    public ReactiveView render() { return div(Text.of("a")); }
                }
                """.formatted(declaration));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-COMPONENT-TYPE-PRIVATE: Type '" + type + "' is private"),
                result.errors().getFirst());
    }

    @Test
    void packagePrivateTypeInAComponent_isAccepted() {
        var result = Compilation.run(processor, HEADER + """
                class Home implements ReactiveComponent {
                    record Item(int id) { }
                    @State Item item;
                    public ReactiveView render() { return div(Text.of(item.id())); }
                }
                """);

        assertEquals(List.of(), result.errors());
    }

    @ParameterizedTest
    @ValueSource(strings = {"static class", "class", "private static class"})
    void nestedComponent_isAnError_andTheComponentThatUsesItIsNotReported(String declaration) {
        var result = Compilation.run(processor, HEADER + """
                class Panel implements ReactiveComponent {
                    @State int done;
                    %s Inner implements ReactiveComponent {
                        String label;
                        Inner(String label) { this.label = label; }
                        public ReactiveView render() { return div(Text.of(label)); }
                    }
                    public ReactiveView render() { return div(a -> a.onClick(() -> done++), new Inner("a")); }
                }
                """.formatted(declaration));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-COMPONENT-NESTED: Component 'Panel.Inner' is declared inside 'Panel'."),
                result.errors().getFirst());
        assertEquals(Set.of("Panel.Inner"), processor.getPoisoned());
    }

    @Test
    void componentInsideAClassThatIsNotAComponent_isAnError() {
        var result = Compilation.run(processor, HEADER + """
                class Kit {
                    static class Forms {
                        static class Field implements StaticComponent {
                            public StaticView render() { return StaticElements.p(Text.of("field")); }
                        }
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-COMPONENT-NESTED: Component 'Kit.Forms.Field' is declared inside 'Kit.Forms'."),
                result.errors().getFirst());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "div(Text.of(titel)) | titel",
            "div(a -> a.id(titel)) | titel",
            "div(new Label(titel)) | titel",
            "div(new Labl(\"a\")) | Labl",
            "dvi() | dvi",
            "div(a -> a.onClick(() -> count++)) | count",
            "div(a -> a.onClick(this::sve)) | this::sve",
            "div(Text.of(this.titel)) | this.titel",
            "div(a -> a.clss(\"x\")) | a.clss",
            "div(a -> a.style(s -> s.colr(\"red\"))) | s.colr",
            "div(a -> a.onClik(() -> save())) | a.onClik"
    })
    void unknownName_isAnErrorThatNamesIt_andTheCompilerDoesNotCrash(String view, String name) {
        var result = Compilation.run(processor, HEADER + """
                class Label implements ReactiveComponent {
                    String text;
                    Label(String text) { this.text = text; }
                    public ReactiveView render() { return div(Text.of(text)); }
                }
                class Editor implements ReactiveComponent {
                    void save() { }
                    public ReactiveView render() { return %s; }
                }
                """.formatted(view));

        var expected = "OBS-NAME-UNRESOLVED: '" + name + "' cannot be found.";
        assertTrue(result.errors().stream().anyMatch(it -> it.startsWith(expected)), result.errors().toString());
        assertEquals(1, result.errors().stream().filter(it -> it.startsWith("OBS-")).count(), result.errors().toString());
        assertEquals(Set.of("Editor"), processor.getPoisoned());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "void go() { } | div(Text.of(titel), Text.of(nme)) | nme titel",
            "void go() { } | div(Text.of(titel), Text.of(titel)) | titel titel",
            "void go() { } | dvi(Text.of(titel)) | dvi titel",
            "void go() { } | div(a -> a.id(titel).clss(\"x\")) | a.id(titel).clss titel",
            "void go() { } | div(a -> a.onClick(this::sve), Text.of(titel)) | this::sve titel",
            "void go() { } | div(a -> a.id(titel).onClick(this::sve)) | this::sve titel",
            "void go() { } | div(Text.of(user.name())) | user",
            "void go() { count = 1; total = 2; } | div(a -> a.onClick(this::go)) | count total"
    })
    void everyUnknownNameOfTheCode_isReportedOnce(String method, String view, String names) {
        var result = Compilation.run(processor, HEADER + """
                class Editor implements ReactiveComponent {
                    %s
                    public ReactiveView render() { return %s; }
                }
                """.formatted(method, view));

        var reported = result.errors().stream()
                .filter(it -> it.startsWith("OBS-"))
                .map(it -> it.replaceFirst("^OBS-NAME-UNRESOLVED: '(.*)' cannot be found\\..*", "$1"))
                .sorted()
                .toList();
        assertEquals(List.of(names.split(" ")), reported, result.errors().toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "void go(Saver saver) { saver.generated(); }",
            "void go(Saver saver) { text = saver.generated(); }",
            "void go(Saver saver) { keep(saver); } void keep(Saver other) { text = other.generated(); }"
    })
    void unknownMethodOfAServerObject_isLeftToJavac_becauseAProcessorMayAddIt(String methods) {
        var result = Compilation.run(processor, HEADER + """
                class Saver { }
                class Editor implements ReactiveComponent {
                    @State String text;
                    %s
                    public ReactiveView render() { return div(a -> a.onClick(this::go), Text.of(text)); }
                }
                """.formatted(methods));

        assertTrue(result.errors().stream().noneMatch(it -> it.startsWith("OBS-NAME-UNRESOLVED")), result.errors().toString());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "void go(Saver saver) { text = saver.save(); } | saver.save | save(java.lang.String), save(Draft)",
            "void go(Saver saver) { saver.save(text, text); } | saver.save | save(java.lang.String), save(Draft)",
            "void go(Saver saver) { saver.save(1); } | saver.save | save(java.lang.String), save(Draft)",
            "void go(Saver saver) { keep(saver); } void keep(Saver other) { other.save(); } | other.save | save(java.lang.String), save(Draft)",
            "void go(Saver saver) { saver.save(new Draft(text)); } | new Draft(text) | Draft(java.lang.String,int)",
            "void go() { text = text.substring(); } | text.substring | substring(int), substring(int,int)",
            "void go() { } final Query<String> found = Query.of((Saver saver) -> saver.save()); | saver.save | save(java.lang.String), save(Draft)",
            "void go() { } final Query<String> found = Query.of((Saver saver) -> saver.save(new Draft(text))); | new Draft(text) | Draft(java.lang.String,int)"
    })
    void callWithWrongArguments_isAnErrorOfTheComponent_andNoClassIsGenerated(String members, String call, String declarations) {
        var result = Compilation.run(processor, SAVER.formatted(members));

        assertEquals(List.of("OBS-NAME-ARGUMENTS-MISMATCH: '" + call + "' cannot be called with these arguments. Its declarations are ["
                             + declarations + "]. Give each parameter a value of its type."), result.errors());
        assertEquals(Set.of("Editor"), processor.getPoisoned());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "void go(Saver saver) { var x = saver.generated(); text = x == null ? \"a\" : \"b\"; }",
            "void go() { } final Query<String> found = Query.of((Saver saver) -> saver.generated());"
    })
    void unknownMethodOfAServerObject_thatGivesTheTypeOfTheResult_isReported(String members) {
        var result = Compilation.run(processor, SAVER.formatted(members));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-NAME-UNRESOLVED: 'saver.generated' cannot be found."), result.errors().toString());
    }

    @Test
    void fieldOfAnUnknownType_isNotAQuery() {
        var result = Compilation.run(processor, HEADER + """
                class Editor implements ReactiveComponent {
                    @State Missing missing;
                    public ReactiveView render() { return div(Text.of("a")); }
                }
                """);

        assertTrue(result.errors().stream().noneMatch(it -> it.startsWith("OBS-")), result.errors().toString());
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

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "div(new Action(this::save, 1)) | OBS-VIEW-COMPONENT-ARGUMENT-SERVER: 'this::save' cannot be the argument 'onPress' of component 'Action'.",
            "div(div(new Action(this::save, 1))) | OBS-VIEW-COMPONENT-ARGUMENT-SERVER: 'this::save' cannot be the argument 'onPress' of component 'Action'.",
            "div(new Action((Saver saver) -> saver.save(), 1)) | OBS-VIEW-COMPONENT-ARGUMENT-SERVER: '(Saver saver)->saver.save()' cannot be the argument 'onPress' of component 'Action'.",
            "div(new Action(saver -> saver.save(), 1)) | OBS-VIEW-COMPONENT-CONSTRUCTOR: The arguments of 'new Action((saver)->saver.save(), 1)' do not agree",
            "div(new Action(event -> plain(), 1)) | OBS-VIEW-COMPONENT-CONSTRUCTOR: The arguments of 'new Action((event)->plain(), 1)' do not agree",
            "div(new Action(this::plain, null)) | OBS-VIEW-COMPONENT-CONSTRUCTOR: The arguments of 'new Action(this::plain, null)' do not agree",
            "div(new Typed(this::save)) | OBS-VIEW-COMPONENT-ARGUMENT-SERVER: 'this::save' cannot be the argument 'onText' of component 'Typed'.",
            "div(new Listener(this::save)) | OBS-VIEW-COMPONENT-CONSTRUCTOR: The arguments of 'new Listener(this::save)' do not agree",
            "div(new Action()) | OBS-VIEW-COMPONENT-CONSTRUCTOR: The arguments of 'new Action()' do not agree"
    })
    void argumentThatDoesNotAgreeWithTheConstructor_isNamed(String view, String message) {
        var result = Compilation.run(processor, HEADER + """
                interface Saver { void save(); }
                class Action implements ReactiveComponent {
                    ua.danyazero.obsession.api.action.BrowserHandler onPress;
                    int size;
                    Action(ua.danyazero.obsession.api.action.BrowserHandler onPress, int size) { this.onPress = onPress; this.size = size; }
                    public ReactiveView render() { return div(a -> a.onClick(onPress), Text.of(size)); }
                }
                class Typed implements ReactiveComponent {
                    ua.danyazero.obsession.api.action.UnaryHandler<String> onText;
                    Typed(ua.danyazero.obsession.api.action.UnaryHandler<String> onText) { this.onText = onText; }
                    public ReactiveView render() { return div(a -> a.onClick(() -> onText.accept("a"))); }
                }
                class Listener implements ReactiveComponent {
                    java.util.function.Consumer<String> onText;
                    Listener(java.util.function.Consumer<String> onText) { this.onText = onText; }
                    public ReactiveView render() { return div(a -> a.onClick(() -> onText.accept("a"))); }
                }
                class Editor implements ReactiveComponent {
                    void save(Saver saver) { saver.save(); }
                    void plain() { }
                    public ReactiveView render() { return %s; }
                }
                """.formatted(view));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith(message), result.errors().getFirst());
        assertEquals(Set.of("Editor"), processor.getPoisoned());
    }

    @Test
    void serverMethod_isAcceptedByAServerHandlerProp() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.action.ServerHandler;
                interface Saver { void save(); }
                class Action implements ReactiveComponent {
                    ServerHandler<Saver> onPress;
                    Action(ServerHandler<Saver> onPress) { this.onPress = onPress; }
                    public ReactiveView render() { return div(a -> a.onClick(onPress), Text.of("save")); }
                }
                class Editor implements ReactiveComponent {
                    void save(Saver saver) { saver.save(); }
                    public ReactiveView render() { return div(new Action(this::save)); }
                }
                """);

        assertTrue(processor.getPoisoned().isEmpty(), result.errors().toString());
        assertTrue(result.errors().stream().noneMatch(it -> it.startsWith("OBS-")), result.errors().toString());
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
