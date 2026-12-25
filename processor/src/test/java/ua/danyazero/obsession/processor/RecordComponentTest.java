package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RecordComponentTest {

    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.action.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;

            interface Saver { void save(String label); }
            record Item(int id, String name) { }
            """;

    private static final String HOME = """
            @Page(path = "/")
            class Home implements ReactiveComponent {
                @State int count;
                @State ReactiveList<Item> items = ReactiveList.of();
                void up() { count++; }
                public ReactiveView render() { return div(button(a -> a.onClick(this::up)), %s); }
            }
            """;

    private static final String CLASS = """
            class Chip implements ReactiveComponent {
                %s;
                Chip(%s) { %s }
                %s
            }
            """;

    private static final String RECORD = """
            record Chip(%s) implements ReactiveComponent {
                %s
            }
            """;

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "String label | public ReactiveView render() { return span(Text.of(@label)); } | new Chip(`n` + count)",
            "String label, int size | public ReactiveView render() { return span(Text.of(@label.trim()), Text.of(@size + 1)); } | new Chip(`n`, count)",
            "long size | public ReactiveView render() { return span(Text.of(`n` + @size)); } | new Chip(count)",
            "BrowserHandler press | public ReactiveView render() { return span(a -> a.onClick(@press)); } | new Chip(this::up)",
            "BrowserHandler press | public ReactiveView render() { return span(a -> a.onClick(() -> @press.accept())); } | new Chip(this::up)",
            "java.util.function.Function<String, String> twice | public ReactiveView render() { return span(a -> a.onClick(() -> { var x = @twice.apply(`a`); })); } | new Chip(x -> x + x)",
            "ReactiveView body | public ReactiveView render() { return span(@body); } | new Chip(span(Text.of(count)))",
            "ReactiveList<Item> all | public ReactiveView render() { return ul(@all.each(Item::id, it -> li(Text.of(it.get().name())))); } | new Chip(items)",
            "Ref<Item> item | public ReactiveView render() { return li(a -> a.onClick(() -> @item.remove()), Text.of(@item.get().name())); } | ul(items.each(Item::id, Chip::new))",
            "Ref<Item> item | public ReactiveView render() { return li(a -> a.onClick(@item::remove), Text.of(@item.get().name())); } | ul(items.each(Item::id, it -> new Chip(it)))",
            "Ref<Item> item | public ReactiveView render() { return li(a -> a.onClick(() -> @item.set(Item::name, `b`))); } | ul(items.each(Item::id, Chip::new))"
    })
    void record_givesTheSamePageAsAClass(String parameters, String render, String use) {
        var body = render.replace('`', '"');
        var home = HOME.formatted(use.replace('`', '"'));
        var expected = compile(classOf(parameters, body.replace("@", "")) + home);

        assertEquals(pageOf(expected), pageOf(compile(RECORD.formatted(parameters, body.replace("@", "")) + home)));
        assertEquals(pageOf(expected), pageOf(compile(RECORD.formatted(parameters, body.replaceAll("@(\\w+)", "$1()")) + home)));
        assertEquals(pageOf(expected), pageOf(compile(RECORD.formatted(parameters, body.replaceAll("@(\\w+)", "this.$1()")) + home)));
    }

    @ParameterizedTest
    @CsvSource({"label", "label()", "this.label()"})
    void rendererOfARecord_readsThePropsThroughTheAccessors(String read) {
        var result = compile(RECORD.formatted("String label, ReactiveView body", """
                void save(Saver saver) { saver.save(%1$s); }
                    public ReactiveView render() { return button(a -> a.onClick(this::save), Text.of(%1$s), span(body)); }
                """.formatted(read)) + HOME.formatted("new Chip(\"n\" + count, span(Text.of(count)))"));

        var renderer = result.generatedSource("Chip$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.text(self.label());"), renderer);
        assertTrue(renderer.contains("self.body()).write();"), renderer);
        assertTrue(bundleOf(result).contains("p.label()"), bundleOf(result));
    }

    @ParameterizedTest
    @CsvSource({"item.get().name()", "item().get().name()", "this.item().get().name()"})
    void serverHandlerOfARecord_getsTheValueOfTheItem(String read) {
        var result = compile(RECORD.formatted("Ref<Item> item", """
                void save(Saver saver) { saver.save(%s); }
                    public ReactiveView render() { return li(a -> a.onClick(this::save)); }
                """.formatted(read)) + HOME.formatted("ul(items.each(Item::id, Chip::new))"));

        var actions = result.generatedSource("Chip$$Actions").orElseThrow();
        assertTrue(actions.contains("save(item$.name());"), actions);
    }

    @Test
    void recordWithASecondConstructor_bindsThePropsThroughIt() {
        var result = compile("""
                record Chip(String first, String second) implements ReactiveComponent {
                    Chip(String only) { this(only, only); }
                    public ReactiveView render() { return span(Text.of(first), Text.of(second)); }
                }
                """ + HOME.formatted("new Chip(\"n\" + count)"));

        assertEquals(2, bundleOf(result).split("\"n\" \\+ \\$count\\(\\)", -1).length - 1, bundleOf(result));
    }

    @Test
    void canonicalConstructorThatIsWritten_bindsAsItIsWritten() {
        var result = compile("""
                record Chip(String first, String second) implements ReactiveComponent {
                    Chip(String first, String second) { this.first = second; this.second = first; }
                    public ReactiveView render() { return span(Text.of(first)); }
                }
                """ + HOME.formatted("new Chip(\"a\" + count, \"b\" + count)"));

        assertTrue(bundleOf(result).contains("\"b\" + $count()"), bundleOf(result));
        assertFalse(bundleOf(result).contains("\"a\" + $count()"), bundleOf(result));
    }

    @Test
    void headRecord_givesItsPropsToTheHead() {
        var result = compile("""
                record Description(String text) implements HeadComponent {
                    public HeadView render() {
                        return ua.danyazero.obsession.api.elements.HeadElements.headOf(
                                ua.danyazero.obsession.api.elements.HeadElements.meta(it -> it.name("description").content(text())));
                    }
                }
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    @Head HeadView head() { return ua.danyazero.obsession.api.elements.HeadElements.headOf(new Description("tasks")); }
                    public ReactiveView render() { return div(a -> a.onClick(() -> count++)); }
                }
                """);

        assertTrue(result.generatedSource("Home$$Page").orElseThrow().contains("tasks"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "@State String label | public ReactiveView render() { return span(); } | OBS-COMPONENT-RECORD-STATE: Component 'Chip' is a record, and its component 'label' has @State or @Bound.",
            "@Bound String label | public ReactiveView render() { return span(); } | OBS-COMPONENT-RECORD-STATE: Component 'Chip' is a record, and its component 'label' has @State or @Bound.",
            "String label | public String label() { return label.trim(); } public ReactiveView render() { return span(); } | OBS-COMPONENT-RECORD-ACCESSOR: Component 'Chip' is a record and declares its own method 'label()'.",
            "String label | Chip { label = label.trim(); } public ReactiveView render() { return span(); } | OBS-COMPONENT-CONSTRUCTOR-BODY:",
            "Ref<Item> item | public ReactiveView render() { return span(Text.of(item() == null ? `a` : `b`)); } | OBS-VALUE-REF-BARE:"
    })
    void whatARecordCannotHave_isAnError(String parameters, String body, String message) {
        var result = Compilation.run(new ObsessionProcessor(), HEADER + RECORD.formatted(parameters, body.replace('`', '"')));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith(message), result.errors().getFirst());
    }

    private static String classOf(String parameters, String body) {
        var declarations = List.of(parameters.split(", (?=\\w+ \\w+$)"));
        var fields = String.join("; ", declarations);
        var assignments = declarations.stream()
                .map(it -> it.substring(it.lastIndexOf(' ') + 1))
                .map(it -> "this." + it + " = " + it + ";")
                .collect(Collectors.joining(" "));

        return CLASS.formatted(fields, parameters, assignments, body);
    }

    private static Compilation compile(String code) {
        var result = Compilation.run(new ObsessionProcessor(), HEADER + code);
        assertTrue(result.errors().stream().noneMatch(it -> it.startsWith("OBS-")), result.errors().toString());

        return result;
    }

    private static String pageOf(Compilation result) {
        return result.generatedSource("Home$$Renderer").orElseThrow() + bundleOf(result);
    }

    private static String bundleOf(Compilation result) {
        return result.files().stream()
                .filter(it -> it.endsWith(".js"))
                .map(it -> result.resource(it).orElseThrow())
                .collect(Collectors.joining());
    }
}
