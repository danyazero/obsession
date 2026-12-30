package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.runtime.PageIndex;

import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JsFunctionTest {

    private static final String EDITOR = """
            package app;
            import ua.danyazero.obsession.api.dom.*;
            import ua.danyazero.obsession.api.js.*;
            @JsModule("%s")
            class Editor {
                @JsFunction static native void focus(HTMLElement el);
                @JsFunction(name = "textOf") static native String text();
                @JsFunction static native void show(String text);
            }
            """;

    private static final String CHART = """
            package app;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import java.util.function.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.js.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            @JsModule("acme-charts/charts.js")
            class Charts {
                record Point(String label, int value) { }
                @JsFunction static native void watch(String name, IntConsumer onSelect);
                @JsFunction static native void points(Consumer<Point> onPoint, String name);
                @JsFunction static native String pick(Predicate<Point> filter);
            }
            interface Sales { String save(String text); int limit(); }
            class Chart implements ReactiveComponent {
                final String name;
                final IntConsumer onSelect;
                Chart(String name, IntConsumer onSelect) { this.name = name; this.onSelect = onSelect; }
                public ReactiveView render() {
                    return div(
                            button(it -> it.onClick(() -> Charts.watch(name, onSelect)), Text.of("Watch")),
                            button(it -> it.onClick(() -> Charts.watch(name, index -> onSelect.accept(index))), Text.of("Watch")));
                }
            }
            @Page(path = "/")
            class Home implements ReactiveComponent {
                @State String text = "";
                @State int selected;
                @State ReactiveList<String> names = ReactiveList.of("a");
                public ReactiveView render() {
                    return div(new Chart(text, index -> selected = index), button(it -> it.onClick(%s), Text.of(text + selected)));
                }
                void put(Sales sales, String value) { text = sales.save(value); }
                ReactiveList<String> own() { return names; }
                String compute() { var now = text; return now; }
            }
            """;

    private static final String HOME = """
            package app;
            import static app.Editor.focus;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import java.util.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            interface Notes { String save(String text); String load(); List<String> all(); int count(); }
            @Page(path = "/")
            class Home implements ReactiveComponent {
                @State String text = "";
                public ReactiveView render() {
                    return div(
                            button(it -> it.onClick(e -> focus(e.target)), Text.of("Focus")),
                            button(it -> it.onClick(%s), Text.of(text)));
                }
                void put(String first, String second) { text = first + second; }
            }
            """;

    private static final String MODULE = "acme-editor/editor.js";

    @TempDir
    Path library;

    static final List<Arguments> HANDLERS = List.of(
            argumentSet("result in a state field", "() -> text = Editor.text()", "$text(_x1() ?? null)"),
            argumentSet("result in an expression", "() -> text = \"a\" + Editor.text()", "$text(\"a\" + (_x1() ?? null))"),
            argumentSet("method of the result", "() -> text = Editor.text().trim()", "nonNull(_x1())"),
            argumentSet("call in a condition", "() -> { if (Editor.text() == null) text = \"\"; }", "if ((_x1() ?? null) === null)"),
            argumentSet("argument from the state", "() -> { Editor.text(); Editor.show(text); }", "_x1($text());"),
            argumentSet("call after a run in a local variable", "(Notes notes) -> { var saved = notes.save(text); Editor.show(saved); Editor.text(); }", "_x1(saved$);"),
            argumentSet("call before a run", "(Notes notes) -> { var now = Editor.text(); Editor.show(now); text = notes.save(now); }", "now$ = _x2() ?? null;"),
            argumentSet("function and a server value in two arguments", "(Notes notes) -> put(notes.load(), Editor.text())", "_0.value, _x1() ?? null);")
    );

    @ParameterizedTest
    @FieldSource("HANDLERS")
    void call_isPrintedInTheHandler(String handler, String expected) {
        var result = Compilation.run(new ObsessionProcessor(), EDITOR.formatted(MODULE), HOME.formatted(handler));

        assertEquals(List.of(), result.errors());
        var bundle = bundleOf(result);
        assertTrue(bundle.contains(expected), bundle);
        assertTrue(bundle.contains("_x0("), bundle);
    }

    static final List<Arguments> CALLBACKS = List.of(
            argumentSet("lambda", "() -> Charts.watch(text, index -> selected = index)", """
                    _x0($text(), (index$) => {
                            startBatch();
                            try {
                              $selected(index$);
                            } finally {
                              endBatch();
                            }
                          });
                    """),
            argumentSet("argument after a lambda", "() -> Charts.points(point -> { var label = point.label(); text = label; }, text)", """
                    _x0((point$) => {
                            startBatch();
                            try {
                              let label$ = nonNull(point$).label;
                              $text(label$);
                            } finally {
                              endBatch();
                            }
                          }, $text());
                    """),
            argumentSet("lambda with a result", "() -> text = Charts.pick(point -> point.value() > selected)", "return nonNull(point$).value > $selected();"),
            argumentSet("server value before the call", "(Sales sales) -> { var limit = sales.limit(); Charts.watch(text, index -> selected = limit); }", "$selected(limit$);"),
            argumentSet("argument of a method that waits for the server", "(Sales sales) -> put(sales, Charts.pick(point -> true))", "})(_x0((point$) => {")
    );

    @ParameterizedTest
    @FieldSource("CALLBACKS")
    void functionArgument_isPrintedAsAHandler(String handler, String expected) {
        var result = Compilation.runAndCompile(new ObsessionProcessor(), Map.of("app/Home", CHART.formatted(handler)));

        assertEquals(List.of(), result.errors());
        var bundle = bundleOf(result);
        assertTrue(bundle.contains(expected.strip()), bundle);
    }

    @Test
    void callbackOfAChild_isTheHandlerOfItsParent() {
        var result = Compilation.runAndCompile(new ObsessionProcessor(), Map.of("app/Home", CHART.formatted("() -> text = \"\"")));

        assertEquals(List.of(), result.errors());
        var bundle = bundleOf(result);
        assertTrue(bundle.contains("_x0($text(), (index$) => {"), bundle);
        assertTrue(bundle.contains("((index$) => {"), bundle);
    }

    static final List<Arguments> MANY_LINES = List.of(
            argumentSet("argument of a method that waits for the server", "(Sales sales) -> put(sales, compute())"),
            argumentSet("list of a method", "() -> selected = own().size()"),
            argumentSet("method in a filter", "() -> selected = names.where(name -> name.equals(compute())).size()")
    );

    @ParameterizedTest
    @FieldSource("MANY_LINES")
    void methodOfTheComponent_isPrintedInEachValue(String handler) {
        var result = Compilation.run(new ObsessionProcessor(), CHART.formatted(handler));

        assertEquals(List.of(), result.errors());
    }

    static final List<Arguments> DEPENDENCIES = List.of(
            argumentSet("statement", "(Sales sales) -> Charts.watch(text, index -> text = sales.save(text))"),
            argumentSet("argument of a method", "(Sales sales) -> Charts.watch(text, index -> put(sales, text))"),
            argumentSet("reference", "(Sales sales) -> Charts.points(point -> { if (sales.limit() > 0) text = \"\"; }, text)")
    );

    @ParameterizedTest
    @FieldSource("DEPENDENCIES")
    void functionArgumentWithADependency_isAnError(String handler) {
        var result = Compilation.run(new ObsessionProcessor(), CHART.formatted(handler));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-JS-FUNCTION-CALLBACK-DEPENDENCY: The argument 'on"), result.errors().getFirst());
    }

    @Test
    void moduleOfAPage_isImported_preloaded_andWrittenToTheIndex() {
        var result = Compilation.run(new ObsessionProcessor(), EDITOR.formatted(MODULE), HOME.formatted("() -> Editor.show(Editor.text())"));

        assertEquals(List.of(), result.errors());
        var bundle = bundleOf(result);
        assertTrue(bundle.contains("import { focus as _x0, show as _x1, textOf as _x2 } from \"./js/acme-editor/editor.js\";\n"), bundle);
        assertTrue(bundle.contains("_x1(_x2() ?? null);"), bundle);
        assertTrue(result.generatedSource("app.Home$$Page").orElseThrow().contains("urls.assets() + \"js/acme-editor/editor.js\""));
        assertEquals(List.of(MODULE), PageIndex.read("test", result.resource(PageIndex.FILE).orElseThrow()).getFirst().modules());
    }

    @Test
    void serverValueInAnArgument_isComputedOnTheServer_andTheBrowserCallsTheFunction() {
        var result = Compilation.run(new ObsessionProcessor(), EDITOR.formatted(MODULE), HOME.formatted("(Notes notes) -> Editor.show(notes.load())"));

        assertEquals(List.of(), result.errors());
        assertTrue(bundleOf(result).matches("(?s).*const (v\\$\\d+_0) = await run\\(r\\$\\d+, 0\\);\\s+startBatch\\(\\);\\s+try \\{\\s+_x1\\(\\1\\.value\\);.*"), bundleOf(result));
        var actions = result.generatedSource("app.Home$$Actions").orElseThrow();
        assertTrue(actions.contains("return notes$.load();"), actions);
    }

    static final List<Arguments> REFUSED = List.of(
            argumentSet("function in a value of the server", "(Notes notes) -> text = notes.save(Editor.text())"),
            argumentSet("function and a server value in one expression", "(Notes notes) -> text = notes.load() + Editor.text()"),
            argumentSet("function and a server value in a condition", "(Notes notes) -> { if (notes.count() > 0 && Editor.text() == null) text = \"\"; }"),
            argumentSet("function in a lambda that the server runs", "(Notes notes) -> notes.all().forEach(note -> Editor.show(note))"),
            argumentSet("reference to a function that the server runs", "(Notes notes) -> notes.all().forEach(Editor::show)")
    );

    @ParameterizedTest
    @FieldSource("REFUSED")
    void functionInCodeThatTheServerRuns_isAnError(String handler) {
        var result = Compilation.run(new ObsessionProcessor(), EDITOR.formatted(MODULE), HOME.formatted(handler));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-STMT-RUN-CLIENT-FUNCTION: A statement that runs on the server uses the function 'Editor."), result.errors().getFirst());
    }

    @Test
    void functionInRender_andInTheFirstValueOfAField_isAnError() {
        var home = HOME.formatted("() -> text = \"\"");
        for (var source : List.of(home.replace("Text.of(text)", "Text.of(text + Editor.text())"), home.replace("text = \"\";\n", "text = Editor.text();\n"))) {
            var result = Compilation.run(new ObsessionProcessor(), EDITOR.formatted(MODULE), source);

            assertEquals(1, result.errors().size(), result.errors().toString());
            assertTrue(result.errors().getFirst().startsWith("OBS-JS-FUNCTION-OUTSIDE-HANDLER: 'Editor.text'"), result.errors().getFirst());
        }
    }

    @Test
    void functionWhoseModulePathIsWrong_isReportedOneTime() {
        var result = Compilation.run(new ObsessionProcessor(), EDITOR.formatted("editor.js"), HOME.formatted("() -> Editor.show(text)"));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-JS-MODULE-PATH"), result.errors().getFirst());
    }

    @Test
    void functionOfALibrary_isReadFromItsClassFile() throws IOException {
        var result = Compilation.run(new ObsessionProcessor(), library(EDITOR.formatted(MODULE)), HOME.formatted("() -> Editor.show(Editor.text())"));

        assertEquals(List.of(), result.errors());
        assertTrue(bundleOf(result).contains("_x1(_x2() ?? null);"), bundleOf(result));
    }

    @Test
    void functionOfALibraryWithAWrongDeclaration_isReportedAtTheCall() throws IOException {
        var result = Compilation.run(new ObsessionProcessor(), library(EDITOR.formatted("editor.js")), HOME.formatted("() -> text = \"\""));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-JS-FUNCTION-INVALID: Function 'Editor.focus'"), result.errors().getFirst());
    }

    private List<String> library(String source) throws IOException {
        var file = Files.createDirectories(library.resolve("src/app")).resolve("Editor.java");
        Files.writeString(file, source);
        var classes = Files.createDirectories(library.resolve("classes"));
        var status = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-proc:none", "-cp", System.getProperty("java.class.path"), "-d", classes.toString(), file.toString());
        assertEquals(0, status);

        return List.of("-cp", classes + File.pathSeparator + System.getProperty("java.class.path"));
    }

    private static String bundleOf(Compilation result) {
        var file = result.files().stream().filter(it -> it.endsWith(".js")).findFirst().orElseThrow();

        return result.resource(file).orElseThrow();
    }
}
