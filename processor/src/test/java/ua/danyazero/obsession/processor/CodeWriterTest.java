package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.runtime.ActionIndex;
import ua.danyazero.obsession.runtime.PageIndex;

import java.io.IOException;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class CodeWriterTest {

    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            """;

    private static final String COUNTER = """
            @ua.danyazero.obsession.api.Page(path = "/", title = "Counter")
            class Home implements ReactiveComponent {
                @State int count;
                public ReactiveView render() {
                    return div(it -> it.onClick(() -> count++), Text.of("n=" + count));
                }
            }
            """;

    private static final String CHILD = """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                @State int count;
                public ReactiveView render() { return div(new Counter(count, () -> count++), Text.of(count)); }
            }
            class Counter implements ReactiveComponent {
                @State int n;
                Runnable onPress;
                Counter(int start, Runnable onPress) { this.n = start; this.onPress = onPress; }
                public ReactiveView render() { return div(it -> it.onClick(() -> { n++; onPress.run(); }), Text.of(n)); }
            }
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void parseOfAText_isReadInTheBrowser_andItsExceptionIsCaught() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String text = "1";
                    @State int count;
                    void read() {
                        try {
                            count = Integer.parseInt(text);
                        } catch (NumberFormatException e) {
                            text = e.getMessage();
                        }
                    }
                    public ReactiveView render() { return div(it -> it.onClick(() -> read()), Text.of(count), Text.of(Integer.parseInt("7"))); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("Home$$Renderer").orElseThrow().contains("Integer.parseInt(\"7\")"));
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$count(parseInt($text()));"), bundle);
        assertTrue(bundle.contains("caught(e$, [\"java.lang.NumberFormatException\"])"), bundle);
    }

    @Test
    void mathCall_isTheSameOnTheServerAndInTheBrowser() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    @State double rate = 1.5;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> count = Math.max(count - 1, 0)),
                                Text.of("" + Math.round(Math.exp(rate))), Text.of("" + Math.ceil(rate)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("Math.round(Math.exp(self.rate))"), renderer);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$count(Math.max(($count() - 1) | 0, 0))"), bundle);
        assertTrue(bundle.contains("toLong(Math.round(Math.exp($rate())))"), bundle);
        assertTrue(bundle.contains("formatDouble(Math.ceil($rate()))"), bundle);
    }

    @Test
    void form_getsItsElementsAndItsEvents() throws IOException {
        var result = Compilation.run(processor, "import static ua.danyazero.obsession.api.elements.ReactiveElements.*;\n" + HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String size = "m";
                    @State String name = "";
                    @State boolean gift;
                    @State boolean active;
                    @State boolean sent;
                    public ReactiveView render() {
                        return form(it -> it.noValidate(true).onSubmit(() -> sent = true),
                                fieldset(it -> it.disabled(sent),
                                        legend(Text.of("Order")),
                                        input(it -> it.autocomplete("name").onInput(e -> name = e.target.value)
                                                .onFocus(() -> active = true).onBlur(() -> active = false)),
                                        input(it -> it.type("checkbox").checked(gift).onChange(e -> gift = e.target.checked)),
                                        select(it -> it.name("size").onChange(e -> size = e.target.value),
                                                option(it -> it.value("s").selected(size.equals("s")), Text.of("Small")),
                                                option(it -> it.value("m").selected(size.equals("m")), Text.of("Medium")))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("booleanAttribute(\"selected\", self.size.equals(\"m\")"), renderer);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("delegateEvents([\"change\", \"input\", \"submit\"]);"), bundle);
        assertTrue(bundle.contains("$name(e$.target.value);"), bundle);
        assertTrue(bundle.contains("$gift(e$.target.checked);"), bundle);
        assertTrue(bundle.contains("$size(e$.target.value);"), bundle);
        assertTrue(bundle.contains("\"selected\", (nonNull($size()) === \"m\")"), bundle);
    }

    @Test
    void methodOfAnElement_isCalledOnTheTargetOfTheEvent() throws IOException {
        var result = Compilation.run(processor, "import static ua.danyazero.obsession.api.elements.ReactiveElements.*;\n" + HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String code = "A-1";
                    public ReactiveView render() {
                        return div(input(it -> it.value(code).onFocus(e -> e.target.select())),
                                input(it -> it.onChange(e -> { code = e.target.value; e.target.focus(); })));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("e$.target.select();"), bundle);
        assertTrue(bundle.contains("$code(e$.target.value);\n      e$.target.focus();"), bundle);
    }

    @Test
    void target_hasTheFieldsOfItsElement() throws IOException {
        var result = Compilation.run(processor, "import static ua.danyazero.obsession.api.elements.ReactiveElements.*;\n" + HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State double price;
                    @State int index;
                    @State boolean needed;
                    public ReactiveView render() {
                        return div(input(it -> it.type("number").onInput(e -> price = e.target.valueAsNumber)),
                                input(it -> it.onBlur(e -> needed = e.target.required)),
                                select(it -> it.onChange(e -> index = e.target.selectedIndex)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$price(e$.target.valueAsNumber);"), bundle);
        assertTrue(bundle.contains("$index(e$.target.selectedIndex);"), bundle);
        assertTrue(bundle.contains("$needed(e$.target.required);"), bundle);
    }

    @Test
    void valueOfAnElementWithoutAValue_isAnError() {
        var result = Compilation.run(processor, "import static ua.danyazero.obsession.api.elements.ReactiveElements.*;\n" + HEADER + """
                class Home implements ReactiveComponent {
                    @State String text;
                    public ReactiveView render() { return div(it -> it.onClick(e -> text = e.target.value)); }
                }
                """);

        assertFalse(result.errors().isEmpty());
    }

    @Test
    void page_getsItsRenderer_itsShell_andItsBundle() throws IOException {
        var result = Compilation.run(processor, HEADER + COUNTER);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.generatedSource("Home$$Renderer").orElseThrow().contains("final class Home$$Renderer"));
        assertTrue(result.generatedSource("Home$$Page").orElseThrow().contains("final class Home$$Page"));

        var hash = processor.getLinks().get("Home").idOf("Home");
        var bundles = bundles(result);
        assertEquals(1, bundles.size(), result.files().toString());
        assertTrue(bundles.getFirst().matches("META-INF/obsession/" + hash + "\\.[0-9a-f]{8}\\.js"), bundles.toString());

        var bundle = result.resource(bundles.getFirst()).orElseThrow();
        assertTrue(bundle.contains("} from \"./" + CodeWriter.readRuntimeManifest().file() + "\";"), bundle);
        assertTrue(bundle.endsWith("start(D_" + hash + ", U_" + hash + ");\n"), bundle);
    }

    @Test
    void stringMethods_areWrittenOnTheServerAndInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    @State String query = "";
                    @State String name = "";
                    public ReactiveView render() {
                        var found = tasks.where(t -> t.title().toLowerCase().contains(query.trim().toLowerCase()));
                        return div(it -> it.onClick(() -> { if (name.equalsIgnoreCase("ann") || name.isBlank()) name = name.strip(); }),
                                Text.of(name.isEmpty() ? "nobody" : name.toUpperCase()),
                                found.each(Task::id, task -> div(Text.of(task.get().title()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("self.tasks.where(t$ -> t$.title().toLowerCase(java.util.Locale.ROOT)"
                + ".contains(self.query.trim().toLowerCase(java.util.Locale.ROOT)));"), renderer);
        assertTrue(renderer.contains("ctx.text(self.name.isEmpty() ? \"nobody\" : self.name.toUpperCase(java.util.Locale.ROOT));"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("where((t$) => nonNull(t$.title).toLowerCase().includes(trim(nonNull($query())).toLowerCase()))"), bundle);
        assertTrue(bundle.contains("() => (nonNull($name()).length === 0) ? \"nobody\" : nonNull($name()).toUpperCase()"), bundle);
        assertTrue(bundle.contains("if (equalsIgnoreCase(nonNull($name()), \"ann\") || isBlank(nonNull($name()))) {"), bundle);
        assertTrue(bundle.contains("$name(strip(nonNull($name())));"), bundle);
    }

    @Test
    void equalsOfWrappersAndEnums_nameAndValueOf_areWrittenOnTheServerAndInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                enum Mood { HAPPY, SAD }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State Mood mood = Mood.HAPPY;
                    @State Integer count = 0;
                    @State Double price = 0.5;
                    @State String last = "";
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> { if (count.equals(3) || price.equals(0.5)) last = mood.name() + String.valueOf(count); }),
                                Text.of(mood.equals(Mood.SAD) || count.equals(3) ? "sad" : String.valueOf(price)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.text(self.mood.equals(Mood.SAD) || self.count.equals(3) ? \"sad\" : \"\" + self.price);"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(nonNull($mood()) === \"SAD\") || (nonNull($count()) === 3) ? \"sad\" : \"\" + formatDouble($price())"), bundle);
        assertTrue(bundle.contains("if ((nonNull($count()) === 3) || Object.is(nonNull($price()), 0.5)) {"), bundle);
        assertTrue(bundle.contains("$last(nonNull($mood()) + (\"\" + $count()));"), bundle);
    }

    @Test
    void wrapperThatJavaUnboxes_isCheckedInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Task(String title, Boolean done) {}
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State Integer value = null;
                    @State Boolean open = true;
                    @State String last = "";
                    @State ReactiveList<Task> tasks = ReactiveList.of();
                    public ReactiveView render() {
                        var done = tasks.where(t -> t.done());
                        var shown = tasks.where(Task::done);
                        return div(it -> it.onClick(() -> { if (open) last = String.valueOf(value == 3); value += 1; }),
                                Text.of(!open ? "closed" : done.size() + " done"),
                                Text.of(open ? "shown: " + shown.size() : "hidden"));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("if (nonNull($open())) {"), bundle);
        assertTrue(bundle.contains("$last(\"\" + (nonNull($value()) === 3));"), bundle);
        assertTrue(bundle.contains("$value((nonNull($value()) + 1) | 0);"), bundle);
        assertTrue(bundle.contains("!nonNull($open()) ? \"closed\" : "), bundle);
        assertTrue(bundle.contains("nonNull($open()) ? \"shown: \" + "), bundle);
        assertTrue(bundle.contains("where((t$) => nonNull(t$.done))"), bundle);
    }

    @Test
    void newRecordInRender_isCreatedByTheRenderer_andIsAnObjectInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    record Item(int id, boolean open) { }
                    @State int count;
                    @State ua.danyazero.obsession.api.list.ReactiveList<Item> items;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> items.removeIf(i -> new Item(i.id(), i.open()).open())),
                                new Child<>(new Item(count, true)),
                                Text.of(new Item(count, true).id()),
                                Text.of(items.where(i -> new Item(i.id(), i.open()).open()).size()),
                                Text.of(items.sumOfInt(i -> new Item(i.id(), true).id())),
                                new Item(count, count > 1).open() ? div(Text.of("open")) : div(Text.of("closed")));
                    }
                }
                class Child<T> implements ReactiveComponent {
                    @State int clicks;
                    T value;
                    Child(T value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> clicks++), Text.of(clicks)); }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("new Child(new Home.Item(self.count, true))"), renderer);
        assertTrue(renderer.contains("ctx.text(new Home.Item(self.count, true).id());"), renderer);
        assertTrue(renderer.contains("if (new Home.Item(self.count, self.count > 1).open()) {"), renderer);

        var bundle = String.join("\n", bundles(result).stream().map(it -> result.resource(it).orElseThrow()).toList());
        assertTrue(bundle.contains("value: () => ({ id: $count(), open: true }),"), bundle);
        assertTrue(bundle.contains("() => ({ id: $count(), open: true }.id)"), bundle);
        assertTrue(bundle.contains("() => ({ id: $count(), open: $count() > 1 }.open)"), bundle);
        assertTrue(bundle.contains("where((i$) => ({ id: i$.id, open: i$.open }.open))"), bundle);
        assertTrue(bundle.contains("(i$) => ({ id: i$.id, open: true }.id)"), bundle);
        assertTrue(bundle.contains("removeIf((i$) => ({ id: i$.id, open: i$.open }.open))"), bundle);
        assertFalse(bundle.contains("=> { id:"), bundle);
    }

    @Test
    void stepOfAWrapper_isCheckedInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State Integer value = null;
                    @State int count = 0;
                    @State String last = "";
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    value++;
                                    count++;
                                    last = "" + --value;
                                    Integer n = value;
                                    n++;
                                    last = "" + n--;
                                }), Text.of(last));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$value((nonNull($value()) + 1) | 0);"), bundle);
        assertTrue(bundle.contains("$count(($count() + 1) | 0);"), bundle);
        assertTrue(bundle.contains("(nonNull($value()), preIntStep($value, -1))"), bundle);
        assertTrue(bundle.contains("n$ = (nonNull(n$) + 1) | 0;"), bundle);
        assertTrue(bundle.contains("(nonNull(n$), ((n$ = (n$ - 1) | 0) + 1) | 0)"), bundle);
    }

    @Test
    void wrapperAssignedToAPrimitive_isCheckedInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Point(int x, Integer y) {}
                interface Pick { void pick(int n); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State Integer value = null;
                    @State int count = 0;
                    @State Point point = new Point(0, 0);
                    public ReactiveView render() {
                        int shown = value;
                        return div(it -> it.onClick(() -> {
                                    count = value;
                                    int n = value;
                                    count = twice(value) + first();
                                    point = new Point(value, value);
                                }),
                                Text.of(shown),
                                new Badge(value, c -> count = c));
                    }
                    int twice(int x) { return x * 2; }
                    int first() { return value; }
                }
                class Badge implements ReactiveComponent {
                    final int count;
                    @State Integer chosen = null;
                    Pick onPick;
                    Badge(int count, Pick onPick) { this.count = count; this.onPick = onPick; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> onPick.pick(chosen)), Text.of(count)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const shown$ = u.computed(() => nonNull($value()));"), bundle);
        assertTrue(bundle.contains("$count(nonNull($value()));"), bundle);
        assertTrue(bundle.contains("let n$ = nonNull($value());"), bundle);
        assertTrue(bundle.contains("})(nonNull($value())) + (() => {"), bundle);
        assertTrue(bundle.contains("return nonNull($value());"), bundle);
        assertTrue(bundle.contains("$point({ x: nonNull($value()), y: $value() });"), bundle);
        assertTrue(bundle.contains("count: () => nonNull($value()),"), bundle);
        assertTrue(bundle.contains("$count(c$);"), bundle);
        assertTrue(bundle.contains("p.onPick(nonNull($chosen()));"), bundle);
    }

    @Test
    void numericCast_isPrintedForTheServerAndForTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State double price = 2.5;
                    @State long total = 0;
                    @State Integer extra = null;
                    @State int count = 0;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    count = (int) (price * 3);
                                    count = (int) total;
                                    total = (long) price;
                                    total = (long) extra;
                                    price = (double) count / 2;
                                }),
                                Text.of("" + (int) price));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("(int) self.price"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$count(toInt($price() * 3));"), bundle);
        assertTrue(bundle.contains("$count($total() | 0);"), bundle);
        assertTrue(bundle.contains("$total(toLong($price()));"), bundle);
        assertTrue(bundle.contains("$total(nonNull($extra()));"), bundle);
        assertTrue(bundle.contains("$price($count() / 2);"), bundle);
        assertTrue(bundle.contains("\"\" + toInt($price())"), bundle);
    }

    @Test
    void compoundAssignmentToANarrowerNumber_isCastInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count = 0;
                    @State long total = 0;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    count += 1.5;
                                    count /= 2.5;
                                    count -= total;
                                    total *= 1.5;
                                    count += 1;
                                }),
                                Text.of(count));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$count(toInt($count() + 1.5));"), bundle);
        assertTrue(bundle.contains("$count(toInt($count() / 2.5));"), bundle);
        assertTrue(bundle.contains("$count(($count() - $total()) | 0);"), bundle);
        assertTrue(bundle.contains("$total(toLong($total() * 1.5));"), bundle);
        assertTrue(bundle.contains("$count(($count() + 1) | 0);"), bundle);
    }

    @Test
    void remainder_isPrintedForTheServerAndForTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int cents = 1299;
                    @State double angle = 0;
                    @State short tick = 0;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    cents %= 100;
                                    angle = (angle + 45) % 360;
                                    tick %= 3;
                                }),
                                Text.of(cents / 100 + "." + cents % 100));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("self.cents % 100"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("intRemainder($cents(), 100)"), bundle);
        assertTrue(bundle.contains("$cents(intRemainder($cents(), 100));"), bundle);
        assertTrue(bundle.contains("$angle(($angle() + 45) % 360);"), bundle);
        assertTrue(bundle.contains("$tick((intRemainder($tick(), 3) << 16) >> 16);"), bundle);
    }

    @Test
    void intArithmetic_wrapsInTheBrowserLikeJava() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count = 0;
                    @State long total = 0;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    count = count * 3 + 1;
                                    count = -count;
                                    count = count / 2;
                                    count += 5;
                                    total = total + count;
                                }),
                                Text.of(count + 1));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("self.count + 1"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$count((Math.imul($count(), 3) + 1) | 0);"), bundle);
        assertTrue(bundle.contains("$count(-$count() | 0);"), bundle);
        assertTrue(bundle.contains("$count(intDivide($count(), 2) | 0);"), bundle);
        assertTrue(bundle.contains("$count(($count() + 5) | 0);"), bundle);
        assertTrue(bundle.contains("$total($total() + $count());"), bundle);
        assertTrue(bundle.contains("($count() + 1) | 0"), bundle);
    }

    @Test
    void stepOfAnInt_wrapsInTheBrowserLikeJava() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count = 0;
                    @State long total = 0;
                    @State String last = "";
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    count++;
                                    total++;
                                    int a = ++count;
                                    int b = count--;
                                    int n = a + b;
                                    n++;
                                    int c = ++n;
                                    int d = n--;
                                    last = "" + (c + d);
                                }), Text.of(last));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$count(($count() + 1) | 0);"), bundle);
        assertTrue(bundle.contains("$total($total() + 1);"), bundle);
        assertTrue(bundle.contains("let a$ = preIntStep($count, 1);"), bundle);
        assertTrue(bundle.contains("let b$ = postIntStep($count, -1);"), bundle);
        assertTrue(bundle.contains("n$ = (n$ + 1) | 0;"), bundle);
        assertTrue(bundle.contains("let c$ = (n$ = (n$ + 1) | 0);"), bundle);
        assertTrue(bundle.contains("let d$ = ((n$ = (n$ - 1) | 0) + 1) | 0;"), bundle);
    }

    @Test
    void shortAndByte_wrapInTheBrowserLikeJava() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State short size = 0;
                    @State byte small = 0;
                    @State int count = 0;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    size++;
                                    small--;
                                    size += 300;
                                    small = (byte) (small * 2);
                                    short before = size++;
                                    count = (short) count + before;
                                }),
                                Text.of("" + size));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("self.size"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$size((($size() + 1) << 16) >> 16);"), bundle);
        assertTrue(bundle.contains("$small((($small() - 1) << 24) >> 24);"), bundle);
        assertTrue(bundle.contains("$size((($size() + 300) << 16) >> 16);"), bundle);
        assertTrue(bundle.contains("$small((Math.imul($small(), 2) << 24) >> 24);"), bundle);
        assertTrue(bundle.contains("let before$ = postIntStep($size, 1, 16);"), bundle);
        assertTrue(bundle.contains("$count(((($count() << 16) >> 16) + before$) | 0);"), bundle);
    }

    @Test
    void stringComparedWithEqualsSign_inAPredicate_isAnError() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    @State String name = "";
                    public ReactiveView render() {
                        return div(tasks.where(t -> t.title() == name).each(Task::id, task -> div(Text.of(task.get().title()))));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        var error = result.errors().getFirst();
        assertTrue(error.startsWith("OBS-VALUE-REFERENCE-COMPARISON: 't.title() == name' compares two values of the type 'java.lang.String'"), error);
        assertTrue(bundles(result).isEmpty());
    }

    @Test
    void stringMethodOutsideTheSubset_isAnError_thatNamesTheSupportedMethods() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String name = "";
                    public ReactiveView render() {
                        return div(Text.of(name.replace("a", "b")));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        var error = result.errors().getFirst();
        assertTrue(error.startsWith("OBS-VALUE-STANDARD-CALL-UNSUPPORTED: Method 'replace(CharSequence, CharSequence)' of 'java.lang.String'"), error);
        assertTrue(error.contains("The supported methods of this type are: length(), isEmpty(),"), error);
        assertTrue(bundles(result).isEmpty());
    }

    @Test
    void doubleInText_isWrittenInTheBrowserAsJavaWritesIt() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State double price = 2.5;
                    @State String last = "";
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> last = "was " + price), Text.of("price " + price), Text.of(last));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$last(\"was \" + formatDouble($price()));"), bundle);
        assertTrue(bundle.contains("\"price \" + formatDouble($price())"), bundle);
    }

    @Test
    void ternaryOfADoubleAndAStringInText_writesTheDoubleAsJavaWritesIt() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State Double price;
                    @State boolean flag;
                    public ReactiveView render() {
                        return div(Text.of("price " + (flag ? price : "none")));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("\"price \" + ($flag() ? formatDouble($price()) : \"none\")"), bundle);
    }

    @Test
    void recordInText_isAnError() {
        var result = Compilation.run(processor, HEADER + """
                record Item(int id) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State Item item = new Item(1);
                    public ReactiveView render() {
                        return div(Text.of("item " + item));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-VALUE-TEXT-OBJECT: 'item' has the type 'Item'"), result.errors().getFirst());
        assertTrue(bundles(result).isEmpty());
    }

    @Test
    void listOfAPropThatAHandlerChanges_isAnError_andNotAPageWithoutCode() {
        var result = Compilation.run(processor, HEADER + """
                record Comment(int id, String text) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Comment> comments;
                    public ReactiveView render() { return div(new Composer(comments)); }
                }
                class Composer implements ReactiveComponent {
                    final ReactiveList<Comment> all;
                    @State int next;
                    Composer(ReactiveList<Comment> all) { this.all = all; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> all.add(new Comment(next, "x"))), Text.of(next)); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("'all' is not a @State field or a query of this component, so 'add' cannot change it"), result.errors().toString());
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void localsOfRender_areCalculatedOneTime_onTheServerAndInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    public ReactiveView render() {
                        var open = tasks.where(t -> !t.done());
                        var count = open.size();
                        return div(Text.of(count + " open"), open.each(Task::id, task -> div(Text.of(task.get().title()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("""
                        ReactiveList<Task> open$ = self.tasks.where(t$ -> !t$.done());
                        int count$ = open$.size();
                """), renderer);
        assertTrue(renderer.contains("ctx.text(count$ + \" open\");"), renderer);
        assertTrue(renderer.contains("for (Task task$ : open$) {"), renderer);

        var hash = processor.getLinks().get("Home").idOf("Home");
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("""
                  const open$ = u.computed(() => query(nonNull($tasks()), [where((t$) => !t$.done)]));
                  const count$ = u.computed(() => nonNull(open$()).length);
                  u.text(0, () => count$() + " open");
                """), bundle);
        assertTrue(bundle.contains("u.list(1, D_" + hash + "_i1, U_" + hash + "_i1, () => nonNull(open$()), (task$) => task$.id);"), bundle);
    }

    @Test
    void rowOfAPlacedComponent_getsANewNameForItsItem_whenTheParentHasALocalWithThisName() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    @State int n;
                    public ReactiveView render() {
                        var item = n + 1;
                        return div(new Rows(tasks, item));
                    }
                }
                class Rows implements ReactiveComponent {
                    final ReactiveList<Task> all;
                    final int extra;
                    Rows(ReactiveList<Task> all, int extra) { this.all = all; this.extra = extra; }
                    public ReactiveView render() { return div(all.each(Task::id, item -> div(Text.of(item.get().title() + extra)))); }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("int item$ = self.n + 1;"), renderer);
        assertTrue(renderer.contains("for (Task item1$ : self.tasks) {"), renderer);
        assertTrue(renderer.contains("ctx.text(item1$.title() + item$);"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(u, item1$) => {"), bundle);
        assertTrue(bundle.contains("text(e0, item1$.value().title + item$())"), bundle);
    }

    @Test
    void localOfAComponentPlacedInARow_getsANewName_whenTheRowHasAnItemWithThisName() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    public ReactiveView render() { return div(tasks.each(Task::id, t -> div(new Badge(t.get().title())))); }
                }
                class Badge implements ReactiveComponent {
                    final String label;
                    Badge(String label) { this.label = label; }
                    public ReactiveView render() {
                        var t = label + "?";
                        return div(Text.of(t));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("String t1$ = t$.title() + \"?\";"), renderer);
        assertTrue(renderer.contains("ctx.text(t1$);"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const t1$ = u.computed(() => t$.value().title + \"?\");"), bundle);
    }

    @Test
    void namesOfTheGeneratedCode_areNeverTheNameOfALocal() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.Ref;
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    @State int n;
                    public ReactiveView render() {
                        var it = n + 1;
                        var p0 = tasks.sortedBy(Task::title);
                        return div(Text.of(it), p0.each(Task::id, Row::new), new Composer(e -> n = it));
                    }
                }
                class Row implements ReactiveComponent {
                    final Ref<Task> task;
                    Row(Ref<Task> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.get().title())); }
                }
                class Composer implements ReactiveComponent {
                    @State int count;
                    final java.util.function.IntConsumer onSend;
                    Composer(java.util.function.IntConsumer onSend) { this.onSend = onSend; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> onSend.accept(count)), Text.of(count)); }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("int it$ = self.n + 1;"), renderer);
        assertTrue(renderer.contains("ReactiveList<Task> p0$ = self.tasks.sortedBy($it -> $it.title());"), renderer);
        assertTrue(renderer.contains("for (Task s$0 : p0$) {"), renderer);
        assertTrue(renderer.contains("new Composer((IntConsumer) Callbacks::none)"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const it$ = u.computed(() => ($n() + 1) | 0);"), bundle);
        assertTrue(bundle.contains("(u, s$0) => {"), bundle);
    }

    @Test
    void itemOfAWhere_isNeverANameOfTheRenderer_orOfALocal() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    @State int n;
                    public ReactiveView render() {
                        var it = n + 1;
                        return div(
                                Text.of(it),
                                Text.of(tasks.where(Task::done).size()),
                                Text.of(tasks.where(self -> self.done()).size()),
                                tasks.where(ctx -> !ctx.done()).each(Task::id, t -> div(Text.of(t.get().title()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("int it$ = self.n + 1;"), renderer);
        assertTrue(renderer.contains(".where(s$0 -> s$0.done())"), renderer);
        assertTrue(renderer.contains(".where(self$ -> self$.done())"), renderer);
        assertTrue(renderer.contains(".where(ctx$ -> !ctx$.done())"), renderer);
    }

    @Test
    void localThatIsAView_isReportedOneTime_whereItIsDeclared_andNotWhereTheViewShowsIt() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        var v = div(Text.of(count));
                        return div(v, count > 0 ? v : null);
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("The local variable 'v' has the type"), result.errors().toString());
    }

    @Test
    void clearAndRemoveIf_changeTheListInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks = ReactiveList.of(new Task(1, "a", true));
                    @State String hidden = "";
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> {
                                    tasks.removeIf(Task::done);
                                    tasks.removeIf(t -> t.title().equals(hidden));
                                    if (tasks.size() > 9) tasks.clear();
                                }),
                                Text.of(tasks.size()));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$tasks.removeIf((s$0) => s$0.done);"), bundle);
        assertTrue(bundle.contains("$tasks.removeIf((t$) => (nonNull(t$.title) === $hidden()));"), bundle);
        assertTrue(bundle.contains("$tasks.clear();"), bundle);
    }

    @Test
    void sumOfAList_isTheSameOnTheServerAndInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Line(int id, int priceCents, int qty, double weight) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Line> lines = ReactiveList.of(new Line(1, 450, 2, 0.5));
                    public ReactiveView render() {
                        return div(Text.of("Total: " + lines.sumOfInt(l -> l.priceCents() * l.qty())),
                                Text.of("Weight: " + lines.sumOfDouble(Line::weight)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains(".sumOfInt(l$ -> l$.priceCents() * l$.qty())"), renderer);
        assertTrue(renderer.contains(".sumOfDouble("), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("sumOfInt(nonNull($lines()), (l$) => Math.imul(l$.priceCents, l$.qty))"), bundle);
        assertTrue(bundle.contains("formatDouble(sumOfDouble(nonNull($lines()), (s$0) => s$0.weight))"), bundle);
    }

    @Test
    void listActionOnALocal_isAnError_becauseTheLocalIsNotAState() {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    public ReactiveView render() {
                        var open = tasks.where(t -> !t.done());
                        return div(it -> it.onClick(() -> open.add(new Task(1, "x", false))), Text.of(open.size()));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("'open' is not a @State field or a query of this component, so 'add' cannot change it"), result.errors().toString());
    }

    @Test
    void handlerOfAnEvent_readsTheEventInTheBrowser_withOrWithoutTheTypeOfTheEvent() {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.elements.ReactiveElements.input;
                import ua.danyazero.obsession.api.Event;
                import ua.danyazero.obsession.api.dom.HTMLInputElement;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String draft = "";
                    @State String last = "";
                    public ReactiveView render() {
                        return div(input(it -> it.onKeyUp(e -> draft = e.target.value)),
                                input(it -> it.onClick(this::typed)),
                                input(it -> it.onClick((Event<HTMLInputElement> e) -> last = e.target.value)), Text.of(draft + last));
                    }
                    void typed(Event<HTMLInputElement> e) { last = e.target.value; }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("listen(e0, \"keyup\", (e$) => {\n    startBatch();\n    try {\n      $draft(e$.target.value);"), bundle);
        assertTrue(bundle.contains("listen(e1, \"click\", (e$) => {\n    startBatch();\n    try {\n      $last(e$.target.value);"), bundle);
        assertTrue(bundle.contains("listen(e2, \"click\", (e$) => {\n    startBatch();\n    try {\n      $last(e$.target.value);"), bundle);
    }

    @Test
    void callbackWithAValue_isAFunctionInTheBrowser_thatTheChildCallsWithItsValue() {
        var result = Compilation.run(processor, HEADER + """
                import java.util.function.Consumer;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String last = "";
                    public ReactiveView render() { return div(new Composer(text -> last = text), Text.of(last)); }
                }
                class Composer implements ReactiveComponent {
                    final Consumer<String> onSend;
                    @State String draft = "hi";
                    Composer(Consumer<String> onSend) { this.onSend = onSend; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> onSend.accept(draft + "!")), Text.of(draft)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("Composer$$Renderer.render(new Composer((Consumer<String>) Callbacks::none), ctx, Boundary.id(0));"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("onSend: (text$) => {"), bundle);
        assertTrue(bundle.contains("$last(text$);"), bundle);
        assertTrue(bundle.contains("p.onSend($draft() + \"!\");"), bundle);
    }

    @ParameterizedTest
    @ValueSource(strings = {"@State int clicks;", ""})
    void browserHandlerOfTheParent_isTheHandlerOfAnEvent_withAndWithoutState(String state) {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.action.BrowserHandler;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Child(() -> count = 0), Text.of(count)); }
                }
                class Child implements ReactiveComponent {
                    %s
                    BrowserHandler clear;
                    Child(BrowserHandler clear) { this.clear = clear; }
                    public ReactiveView render() { %sreturn div(it -> it.onClick(clear), Text.of("x")); }
                }
                """.formatted(state, read(state)));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$count(0);"), bundle);
        assertTrue(bundle.contains(state.isEmpty() ? "u.listen(e0, \"click\", () => {" : "u.listen(e0, \"click\", p.clear, true);"), bundle);
        assertEquals(!state.isEmpty(), bundle.contains("clear: () => {"), bundle);
    }

    @ParameterizedTest
    @ValueSource(strings = {"@State int clicks;", ""})
    void serverHandlerOfTheParent_waitsInTheQueueOfTheParent_withAndWithoutState(String state) {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.action.ServerHandler;
                interface Notes { void clear(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Child(this::wipe), Text.of(count)); }
                    void wipe(Notes notes) { notes.clear(); count = 0; }
                }
                class Child implements ReactiveComponent {
                    %s
                    ServerHandler<Notes> clear;
                    Child(ServerHandler<Notes> clear) { this.clear = clear; }
                    public ReactiveView render() { %sreturn div(it -> it.onClick(clear), Text.of("x")); }
                }
                """.formatted(state, read(state)));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.generatedSource("Home$$Actions").isPresent(), result.files().toString());
        assertTrue(result.generatedSource("Child$$Actions").isEmpty(), result.files().toString());
        var home = processor.getLinks().get("Home").idOf("Home");
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertEquals(1, bundle.split("u\\.queue\\(\\)").length - 1, bundle);
        assertTrue(bundle.contains("await call(status$wipe, \"" + home + "\", ["), bundle);
        var handler = "queue(status$wipe, async () => {";
        assertTrue(bundle.contains(state.isEmpty() ? "u.listen(e0, \"click\", " + handler : "clear: " + handler), bundle);
        assertEquals(!state.isEmpty(), bundle.contains("u.listen(e0, \"click\", p.clear, true);"), bundle);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "ServerHandler<Notes> | this::one",
            "ServerHandler<Notes> | (Notes notes) -> notes.clear()",
            "BiServerHandler<Notes, Log> | this::two",
            "ServerEventHandler<HTMLElement, Notes> | this::event"
    })
    void serverHandlerForAComponentWithState_hasItsTypeInTheRenderer(String type, String argument) {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.action.*;
                import ua.danyazero.obsession.api.Event;
                import ua.danyazero.obsession.api.dom.*;
                interface Notes { void clear(); }
                interface Log { void add(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Child(%2$s), Text.of(count)); }
                    void one(Notes notes) { notes.clear(); }
                    void two(Notes notes, Log log) { notes.clear(); log.add(); }
                    void event(Event<HTMLElement> event, Notes notes) { notes.clear(); }
                }
                class Child implements ReactiveComponent {
                    @State int clicks;
                    %1$s save;
                    Child(%1$s save) { this.save = save; }
                    public ReactiveView render() { return div(it -> it.onClick(save), Text.of(clicks)); }
                }
                """.formatted(type, argument));

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("new Child((" + type + ") Callbacks::none)"), renderer);
    }

    @Test
    void handlerPropWithAConstructorForEachKind_getsAHandlerOfTheChosenType_alsoThroughAnotherComponent() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.action.*;
                import ua.danyazero.obsession.api.dom.*;
                interface Notes { void clear(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        return div(new Press(this::one), new Press(() -> count++), new Bar<>(this::one, "a"), Text.of(count));
                    }
                    void one(Notes notes) { notes.clear(); }
                }
                class Bar<T> implements ReactiveComponent {
                    Handler action;
                    T value;
                    <A> Bar(UnaryHandler<A> action, T value) { this.action = action; this.value = value; }
                    public ReactiveView render() { return div(new Press(action)); }
                }
                class Press implements ReactiveComponent {
                    @State int clicks;
                    Handler action;
                    Press(Handler action) { this.action = action; }
                    Press(BrowserHandler action) { this.action = action; }
                    Press(BrowserEventHandler<HTMLElement> action) { this.action = action; }
                    <A> Press(ServerHandler<A> action) { this.action = action; }
                    public ReactiveView render() { return div(it -> it.onClick(action), Text.of(clicks)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("new Press((ServerHandler<Notes>) Callbacks::none)"), renderer);
        assertTrue(renderer.contains("new Press((BrowserHandler) Callbacks::none)"), renderer);
        assertTrue(renderer.contains("new Press((UnaryHandler<Notes>) Callbacks::none)"), renderer);
    }

    @ParameterizedTest
    @ValueSource(strings = {"@State int clicks;", ""})
    void nullInPlaceOfAHandler_isNoHandler_withAndWithoutState(String state) {
        var result = Compilation.run(processor, HEADER + optionalHandler("null", state));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertEquals(!state.isEmpty(), bundle.contains("clear: null,"), bundle);
        assertEquals(!state.isEmpty(), bundle.contains("\"click\", p.clear, true);"), bundle);
        assertTrue(bundle.contains(state.isEmpty() ? "if (null !== null) {" : "if (p.clear !== null) {"), bundle);
    }

    @ParameterizedTest
    @ValueSource(strings = {"@State int clicks;", ""})
    void handlerInParentheses_isTheHandler_withAndWithoutState(String state) {
        var result = Compilation.run(processor, HEADER + optionalHandler("(() -> count = 0)", state));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertEquals(!state.isEmpty(), bundle.contains("\"click\", p.clear, true);"), bundle);
        assertTrue(bundle.contains(state.isEmpty() ? "if (true) {" : "if (p.clear !== null) {"), bundle);
        assertTrue(bundle.contains("$count(0);"), bundle);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "it.onClick(save), new Child((editing ? save : edit))",
            "it.onClick(save), new Child(editing ? save : null)",
            "it.onClick(save), new Child(editing ? () -> editing = false : () -> editing = true)"
    })
    void callbackOfAComponentThatATernarySelects_isReportedOneTime(String view) {
        var result = Compilation.run(processor, HEADER + selectedHandler(view));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VIEW-CALLBACK-ARGUMENT-CONDITIONAL"), result.errors().toString());
    }

    @Test
    void ternaryOfAnEvent_selectsTheCallbackAtTheEvent_andTheCallbacksStayPlainProps() {
        var result = Compilation.run(processor, HEADER + selectedHandler("it.onClick(editing ? save : null), new Child(edit)"));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("""
                  const h0_0 = () => {
                    if ($editing()) {
                      return p.save;
                    }
                    return null;
                  };
                  u.listen(e0, "click", (event) => h0_0()?.(event), true);
                  u.listen(e1, "click", p.edit, true);
                """), bundle);
    }

    @Test
    void ternaryOfAnEvent_inAPlacedComponent_selectsTheHandlersOfTheParent() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Child(count > 0, () -> count = 0, null), Text.of(count)); }
                }
                class Child implements ReactiveComponent {
                    boolean active;
                    ua.danyazero.obsession.api.action.BrowserHandler clear;
                    ua.danyazero.obsession.api.action.BrowserHandler other;
                    Child(boolean active, ua.danyazero.obsession.api.action.BrowserHandler clear, ua.danyazero.obsession.api.action.BrowserHandler other) {
                        this.active = active;
                        this.clear = clear;
                        this.other = other;
                    }
                    public ReactiveView render() { return div(it -> it.onClick(active ? clear : other), Text.of("x")); }
                }
                """);

        assertEquals(List.of(), result.errors());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("if (($count() > 0)) {\n      return () => {"), bundle);
        assertTrue(bundle.contains("    return null;\n  };"), bundle);
    }

    @Test
    void ternaryOfServerHandlers_keepsTheStatusOfEachOne() {
        var result = Compilation.run(processor, HEADER + """
                interface Notes { void save(); void clear(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State boolean editing;
                    public ReactiveView render() { return div(it -> it.onClick(editing ? this::save : this::clear), Text.of("x")); }
                    void save(Notes notes) { notes.save(); }
                    void clear(Notes notes) { notes.clear(); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("if ($editing()) {\n      return queue(status$save, async () => {"), bundle);
        assertTrue(bundle.contains("    return queue(status$clear, async () => {"), bundle);
    }

    @Test
    void conditionInsideAHandler_isAccepted_asTheErrorOfATernaryRecommends() {
        var result = Compilation.run(processor, HEADER
                + selectedHandler("it.onClick(save), new Child(() -> { if (editing) save.accept(); else toggle(); })"));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("if ($editing()) {\n        p.save();\n      } else {"), bundle);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "list::clear                | () -> list.clear()",
            "this.list::clear           | () -> this.list.clear()",
            "list.isEmpty() ? null : list::clear | list.isEmpty() ? null : () -> list.clear()"
    })
    void referenceToAnActionOfAList_onAnEvent_isTheSameAsTheLambda(String reference, String lambda) {
        assertEquals(bundleOfActions("it.onClick(" + lambda + ")", "null", "null"), bundleOfActions("it.onClick(" + reference + ")", "null", "null"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"@State int clicks;", ""})
    void referencesToTheActionsOfAListAndOfARow_areCallbacks_withAndWithoutState(String state) {
        var bundle = bundleOfActions("it.onClick(() -> { })", "list::clear", "list::add", state);

        assertTrue(bundle.contains("$list.clear();"), bundle);
        assertTrue(bundle.contains("x$.remove();"), bundle);
        assertTrue(bundle.contains("x$.replace("), bundle);
        assertTrue(bundle.matches("(?s).*\\$list\\.add\\(.+?\\);.*"), bundle);
        assertTrue(state.isEmpty() || bundle.matches("(?s).*send: \\((s\\$\\d+)\\) => \\{\\s+startBatch\\(\\);\\s+try \\{\\s+\\$list\\.add\\(\\1\\);.*"), bundle);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "BrowserHandler | () -> count = 0 | @State int clicks;",
            "BrowserHandler | () -> count = 0 | ''",
            "BrowserEventHandler<HTMLElement> | e -> count = 0 | @State int clicks;",
            "BrowserEventHandler<HTMLElement> | e -> count = 0 | ''",
            "ServerHandler<Notes> | this::wipe | @State int clicks;",
            "ServerHandler<Notes> | this::wipe | ''"
    })
    void referenceToACallback_isTheCallback(String type, String argument, String state) {
        var direct = Compilation.run(new ObsessionProcessor(), HEADER + referencedCallback(type, argument, state, "save", "save"));
        var reference = Compilation.run(new ObsessionProcessor(), HEADER + referencedCallback(type, argument, state, "save::accept", "this.save::accept"));

        assertEquals(List.of(), direct.errors());
        assertEquals(List.of(), reference.errors());
        var expected = direct.resource(bundles(direct).getFirst()).orElseThrow();
        var bundle = reference.resource(bundles(reference).getFirst()).orElseThrow();
        assertEquals(!state.isEmpty(), bundle.contains("\"click\", nonNull(p.save), true);"), bundle);
        assertEquals(!state.isEmpty(), bundle.contains("send: nonNull(p.save),"), bundle);
        assertEquals(body(expected), body(bundle).replace("nonNull(p.save)", "p.save"));
        if (!state.isEmpty()) {
            var renderer = reference.generatedSource("Child$$Renderer").orElseThrow();
            assertTrue(renderer.contains("Objects.requireNonNull(self.save);"), renderer);
            assertTrue(renderer.contains("new Inner(self.save::accept)"), renderer);
        }
    }

    @Test
    void referenceToANullCallback_failsOnTheServer_asInJava() {
        var result = Compilation.run(processor, HEADER + referencedCallback("BrowserHandler", "null", "", "save::accept", "save::accept"));

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("Objects.requireNonNull(null);"), renderer);
        assertTrue(renderer.contains("new Inner(Objects.requireNonNull(null))"), renderer);
    }

    @Test
    void ternaryWithReferencesToCallbacks_checksOnlyTheSelectedOne() {
        var result = Compilation.run(processor, HEADER + referencedCallback("BrowserHandler", "() -> count = 0", "@State int clicks;",
                "clicks > 0 ? save::accept : null", "save"));

        assertEquals(List.of(), result.errors());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("return nonNull(p.save);\n    }\n    return null;"), bundle);
        var renderer = result.generatedSource("Child$$Renderer").orElseThrow();
        assertTrue(renderer.contains("if (self.clicks > 0) {\n            Objects.requireNonNull(self.save);\n        }\n        ctx.write("), renderer);
    }

    @Test
    void referenceToACallbackWithAConvertedParameter_isAnError() {
        var result = Compilation.run(processor, HEADER + """
                class Child implements ReactiveComponent {
                    @State int n;
                    java.util.function.IntConsumer save;
                    Child(java.util.function.IntConsumer save) { this.save = save; }
                    public ReactiveView render() { return div(new Inner(save::accept), Text.of(n)); }
                }
                class Inner implements ReactiveComponent {
                    java.util.function.Consumer<Integer> send;
                    Inner(java.util.function.Consumer<Integer> send) { this.send = send; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> send.accept(1)), Text.of("x")); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-STMT-HANDLER-REFERENCE-FOREIGN"), result.errors().toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"list::removeIf", "System.out::println", "ReactiveList::clear"})
    void referenceToAnotherMethod_isAnError(String reference) {
        var type = switch (reference) {
            case "list::removeIf" -> "java.util.function.Consumer<java.util.function.Predicate<String>>";
            case "ReactiveList::clear" -> "java.util.function.Consumer<ReactiveList<String>>";
            default -> "java.util.function.Consumer<String>";
        };
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<String> list;
                    public ReactiveView render() { return div(new Child(%s), Text.of(list.size())); }
                }
                class Child implements ReactiveComponent {
                    @State int n;
                    %s send;
                    Child(%s send) { this.send = send; }
                    public ReactiveView render() { return div(Text.of(n)); }
                }
                """.formatted(reference, type, type));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-STMT-HANDLER-REFERENCE-FOREIGN"), result.errors().toString());
    }

    static List<Arguments> returningCallbacks = List.of(
            argumentSet("supplier", "Supplier<Integer>", "() -> count + 1", "next.get()", "return ($count() + 1) | 0;"),
            argumentSet("primitive supplier", "IntSupplier", "() -> boxed", "next.getAsInt()", "return nonNull($boxed());"),
            argumentSet("block", "IntSupplier", "() -> { return boxed; }", "next.getAsInt()", "return nonNull($boxed());"),
            argumentSet("method", "Supplier<Integer>", "this::following", "next.get()", "return ($count() + 1) | 0;"),
            argumentSet("function", "Function<Integer, Integer>", "n -> { if (n > 3) return 0; return n + count; }",
                    "next.apply(count)", "+ $count()) | 0;"),
            argumentSet("operator", "UnaryOperator<Integer>", "n -> n", "next.apply(count)", "return n$;"),
            argumentSet("action of a list", "Predicate<Integer>", "list::add", "next.test(count) ? 1 : 0", "return $list.add(")
    );

    @ParameterizedTest
    @FieldSource("returningCallbacks")
    void callbackThatReturnsAValue_isCalledInAHandler(String type, String argument, String call, String returned) {
        for (var state : List.of("@State int count;", "int count;")) {
            var result = Compilation.run(new ObsessionProcessor(), HEADER + returningCallback(type, argument, state,
                    "it.onClick(() -> show.accept(" + call + "))"));

            assertEquals(List.of(), result.errors());
            assertEquals(List.of(), result.warnings());
            var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
            assertTrue(bundle.contains(returned), bundle);
            if (state.startsWith("@State")) {
                assertTrue(bundle.contains("p.show(") && bundle.contains("p.next("), bundle);
                var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
                assertTrue(renderer.contains("Callbacks::unavailable"), renderer);
            }
        }
    }

    @Test
    void callbackThatReturnsAValue_isAnErrorInRender() {
        var result = Compilation.run(processor, HEADER + returningCallback("Supplier<Integer>", "() -> count + 1", "@State int count;",
                "it.id(\"n\" + next.get())"));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VALUE-CALLBACK-CALL-OUTSIDE-HANDLER"), result.errors().toString());
    }

    @Test
    void listWithAnEmptyView_calculatesItsQueryOneTime_onTheServerAndInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Item(int id, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Item> items;
                    public ReactiveView render() {
                        return div(items.where(it -> !it.done()).sortedBy(Item::id).each(Item::id, item -> div(Text.of("x"))).empty(div(Text.of("No items"))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var home = processor.getLinks().get("Home").idOf("Home");

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ReactiveList<Item> s$0 = self.items.where(it$ -> !it$.done()).sortedBy($it -> $it.id());"), renderer);
        assertTrue(renderer.contains("if (s$0.size() == 0) {"), renderer);
        assertTrue(renderer.contains("for (Item item$ : s$0) {"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const s$0 = u.computed(() => query(nonNull($items()), [where((it$) => !it$.done), sortedBy(\"id\")]));"), bundle);
        assertTrue(bundle.contains("u.list(0, D_" + home + "_f0_i0, U_" + home + "_f0_i0, () => s$0(), (item$) => item$.id);"), bundle);
        assertTrue(bundle.contains("u.show(0, () => s$0().length === 0, D_"
                + home + "_t0, U_" + home + "_t0, D_" + home + "_f0, U_" + home + "_f0);"), bundle);
    }

    @Test
    void emptyViewInARow_keepsItsQueryInTheRow_whereItReadsTheItem() {
        var result = Compilation.run(processor, HEADER + """
                record Sub(int id, boolean done) { }
                record Task(int id, ReactiveList<Sub> subs) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(Task::id, t -> div(
                                t.get().subs().where(s -> !s.done()).each(Sub::id, s -> div(Text.of("x"))).empty(div(Text.of("Done"))))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var home = processor.getLinks().get("Home").idOf("Home");

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("""
                            ctx.open(Boundary.key(keys$0.next(t$.id())));
                            ReactiveList<Sub> s$0 = t$.subs().where(s$ -> !s$.done());
                """), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("""
                  const U_%s_i0 = (u, t$) => {
                    const s$0 = u.computed(() => query(nonNull(field(t$, "subs")), [where((s$) => !s$.done)]));
                """.formatted(home)), bundle);
        assertTrue(bundle.contains("u.show(0, () => s$0().length === 0, D_" + home + "_i0_t0"), bundle);
    }

    @Test
    void pageWithAList_getsItsBundle_withTheListAndItsRow() {
        var result = Compilation.run(processor, HEADER + """
                record Item(int id, String title) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Item> items;
                    public ReactiveView render() {
                        return div(items.each(Item::id, item -> div(Text.of(item.get().title()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var hash = processor.getLinks().get("Home").idOf("Home");
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const $items = u.listState(s.items);"), bundle);
        assertTrue(bundle.contains("const U_" + hash + "_i0 = (u, item$) => {"), bundle);
        assertTrue(bundle.contains("u.list(0, D_" + hash + "_i0, U_" + hash + "_i0, () => nonNull($items()), (item$) => item$.id);"), bundle);
    }

    @Test
    void listStateWithItems_isAccepted_andTheBrowserGetsTheItemsAsItsFirstState() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State boolean open;
                    public ReactiveView render() { return div(open ? new Names() : null); }
                }
                class Names implements ReactiveComponent {
                    @State ReactiveList<String> names = ReactiveList.of("a", "b");
                    public ReactiveView render() { return div(Text.of(names.size())); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(z) => ({ names: [\"a\", \"b\"], ...z })"), bundle);
        assertTrue(bundle.contains("const $names = u.listState(s.names);"), bundle);
    }

    @Test
    void componentWithAList_getsARendererThatCompiles() {
        var result = Compilation.run(processor, HEADER + """
                record Item(int id, String title) { }
                class Items implements ReactiveComponent {
                    @State ReactiveList<Item> items;
                    public ReactiveView render() {
                        return div(items.each(Item::id, item -> div(Text.of(item.isFirst() ? "first" : item.get().title()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Items$$Renderer").orElseThrow();
        assertTrue(renderer.contains("for (Item item$ : items$0) {"), renderer);
    }

    @Test
    void listOfStringsWithoutAKey_getsARendererThatCompiles_andABundleThatKeysRowsByTheItem() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Names implements ReactiveComponent {
                    @State ReactiveList<String> names = ReactiveList.of("Milk", "Bread", "Milk");
                    public ReactiveView render() {
                        return div(names.each(name -> div(Text.of(name.get()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Names$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.open(Boundary.key(keys$0.next(name$)));"), renderer);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(name$) => name$);"), bundle);
    }

    @Test
    void listOfAQuery_getsABundleThatImportsTheStagesFromTheRuntime() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                record Task(int id, String title, boolean done) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Tasks implements ReactiveComponent {
                    @State ReactiveList<Task> tasks;
                    public ReactiveView render() {
                        return div(tasks.where(Task::done).sortedBy(Task::title).reversed()
                                .each(Task::id, task -> div(Text.of(task.get().title()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("() => query(nonNull($tasks()), [where((s$0) => s$0.done), sortedBy(\"title\"), reversed])"), bundle);

        var manifest = new Properties();
        try (var in = CodeWriterTest.class.getClassLoader().getResourceAsStream(CodeWriter.MANIFEST)) {
            manifest.load(in);
        }
        assertTrue(List.of(manifest.getProperty("exports").split(",")).containsAll(List.of("query", "where", "sortedBy", "reversed")),
                manifest.toString());
    }

    @Test
    void listInAFieldOfAnItem_isReadWithField_soThatItsRowsCanChangeIt() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                record Group(int id, ReactiveList<Integer> nums) { }
                class Num implements ReactiveComponent {
                    @State int clicks;
                    Ref<Integer> n;
                    Num(Ref<Integer> n) { this.n = n; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> n.remove()), Text.of(n.get() + clicks)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Group> groups;
                    public ReactiveView render() {
                        return div(groups.each(Group::id, g -> div(g.get().nums().each(n -> new Num(n)), Text.of(g.get().nums().size()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("() => nonNull(field(g$, \"nums\")), (n$) => n$, undefined, true);"), bundle);
        assertTrue(bundle.contains("() => nonNull(field(g$, \"nums\")).length"), bundle);

        var manifest = new Properties();
        try (var in = CodeWriterTest.class.getClassLoader().getResourceAsStream(CodeWriter.MANIFEST)) {
            manifest.load(in);
        }
        assertTrue(List.of(manifest.getProperty("exports").split(",")).contains("field"), manifest.toString());
    }

    @Test
    void listWithARowComponent_getsARendererThatCompiles_andABundleWhereTheRowIsTheComponent() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Task implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.get().title() + task.index() + clicks)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> new Task(task)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("Task$$Renderer.render(new Task(ctx.ref(task$, index$0, items$0.size())), ctx, Boundary.key(keys$0.next(task$.id())));"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(u, task$, s) => U_"), bundle);
        assertTrue(bundle.contains("task: () => task$,"), bundle);
        assertTrue(bundle.contains("(task$) => task$.id, undefined, true);"), bundle);
    }

    @Test
    void rowComponentThatGivesItsRefToAChild_givesTheChildARef() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Badge implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Badge(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.get().title() + task.index() + clicks)); }
                }
                class Row implements ReactiveComponent {
                    Ref<TaskData> task;
                    Row(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(new Badge(task)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    @State boolean open;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> new Row(task)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("new Badge(ctx.ref(task$, index$0, items$0.size()))"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(task$) => task$.id, undefined, true);"), bundle);
    }

    @Test
    void refInsideARow_isARefForTheChild_alsoInACondition() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Badge implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Badge(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.get().title() + task.index() + clicks)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    @State boolean open;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(open ? new Badge(task) : null)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("new Badge(ctx.ref(task$, index$0, items$0.size()))"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(task$) => task$.id, undefined, true);"), bundle);
    }

    @Test
    void refOfAnOuterRow_isARefForTheChildOfAnInnerRow() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Badge implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Badge(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.get().title() + task.index() + clicks)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    @State boolean open;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(tasks.each(TaskData::id, inner -> div(new Badge(task), new Badge(inner))))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("new Badge(ctx.ref(task$, index$0, items$0.size()))"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(renderer.contains("new Badge(ctx.ref(inner$, index$1, items$1.size()))"), renderer);
        assertTrue(bundle.contains("(task$) => task$.id, undefined, true);"), bundle);
    }

    @Test
    void contentOfASlotInARow_canGiveTheRefToAChild_andReadThePosition() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Badge implements ReactiveComponent {
                    @State int clicks;
                    Ref<TaskData> task;
                    Badge(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.get().title() + task.index() + clicks)); }
                }
                class Card implements ReactiveComponent {
                    @State boolean shown;
                    ReactiveChild body;
                    Card(ReactiveChild body) { this.body = body; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> shown = !shown), shown ? body : null); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    @State boolean open;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(new Card(div(new Badge(task), div(Text.of(task.index())))))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
    }

    @Test
    void listWithARowComponentThatGetsASeed_givesTheSeedOnTheServer_andAFunctionOfTheItemInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Task implements ReactiveComponent {
                    @State int clicks;
                    @State String label;
                    Ref<TaskData> task;
                    Task(Ref<TaskData> task, String label) { this.task = task; this.label = label; }
                    public ReactiveView render() { return div(Text.of(task.get().title() + task.index() + clicks + label)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> new Task(task, task.get().title() + "!")));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("new Task(ctx.ref(task$, index$0, items$0.size()), task$.title() + \"!\")"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("(task$) => task$.id, (task$) => ({ label: task$.value().title + \"!\" }), true);"), bundle);
    }

    @Test
    void pageWithLinkErrors_getsNoCode() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(new Missing()); }
                }
                """);

        assertFalse(result.errors().isEmpty());
        assertTrue(bundles(result).isEmpty(), result.files().toString());
        assertTrue(result.generatedSource("Home$$Page").isEmpty());
    }

    @Test
    void loaderOfAChild_isCalledByItsRenderer_withADependencyFromTheContext() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(new Tasks()); }
                }
                class Tasks implements ReactiveComponent {
                    @State int total;
                    @ua.danyazero.obsession.api.Load void load(java.time.Clock clock) { total = clock.instant().getNano(); }
                    public ReactiveView render() { return div(Text.of(total)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("Home$$Renderer").orElseThrow()
                .contains("Tasks$$Renderer.render(new Tasks(), ctx, Boundary.id(0));"));
        assertTrue(result.generatedSource("Tasks$$Renderer").orElseThrow()
                .contains("self.load(ctx.dependency(Clock.class));\n        ctx.open(at, "));
    }

    @Test
    void childComponentWithState_getsARendererOfItsOwn_andIsBoundByItsParent() throws IOException {
        var result = Compilation.run(processor, HEADER + CHILD);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var link = processor.getLinks().get("Home");
        var counter = link.idOf("Counter");

        assertTrue(result.generatedSource("Home$$Renderer").orElseThrow()
                .contains("Counter$$Renderer.render(new Counter(self.count, (Runnable) Callbacks::none), ctx, Boundary.id(0));"));
        assertTrue(result.generatedSource("Counter$$Renderer").orElseThrow().contains("final class Counter$$Renderer"));

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("u.component(0, D_" + counter + ", U_" + counter + ", {\n    onPress: () => {"), bundle);
        assertTrue(bundle.contains("}, { n: $count() });"), bundle);
        assertTrue(bundle.contains("p.onPress();"), bundle);
    }

    @Test
    void placedComponentWithABoundField_readsAndWritesTheStateOfItsParent() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Profile implements ReactiveComponent {
                    @State String name = "";
                    public ReactiveView render() { return div(new TextField(name), Text.of("Hello, " + name)); }
                }
                class TextField implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound String value;
                    TextField(String value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> value = ""), Text.of(value)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("TextField$$Renderer").isEmpty());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$name(\"\");"), bundle);
    }

    @Test
    void boundFieldOfAComponentWithState_isTheSignalOfTheParent_andIsPassedOnToAPlacedChild() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Profile implements ReactiveComponent {
                    @State String name = "";
                    public ReactiveView render() { return div(new Form(name), Text.of("Hello, " + name)); }
                }
                class Form implements ReactiveComponent {
                    @State int edits;
                    @ua.danyazero.obsession.api.Bound String value;
                    Form(String value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> edits++), new TextField(value), Text.of(edits)); }
                }
                class TextField implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound String value;
                    TextField(String value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> value = ""), Text.of(value)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("Profile$$Renderer").orElseThrow()
                .contains("Form$$Renderer.render(new Form(self.name), ctx, Boundary.id(0));"));
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("value: $name,"), bundle);
        assertTrue(bundle.contains("p.value(\"\");"), bundle);
    }

    @Test
    void rowThatGetsItsRefAsABoundField_isAnError_becauseTheItemOfAListIsNotAPlace() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Row implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound Ref<TaskData> task;
                    Row(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(Text.of(task.get().title())); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, Row::new), tasks.each(TaskData::id, task -> new Row(task)));
                    }
                }
                """);

        assertEquals(2, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().get(0).contains("The Ref of a row is given to 'task', which is @Bound in 'Row'."), result.errors().toString());
        assertTrue(result.errors().get(1).contains(": task is given to 'task', which is @Bound in 'Row'."), result.errors().toString());
    }

    @Test
    void wrapperWithState_writesTheContentOfTheCaller_andBindsItAtItsSlot() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Panel(div(a -> a.onClick(() -> count++), Text.of(count)))); }
                }
                class Panel implements ReactiveComponent {
                    @State boolean open = true;
                    ReactiveChild body;
                    Panel(ReactiveChild body) { this.body = body; }
                    public ReactiveView render() { return div(a -> a.onClick(() -> open = !open), open ? body : null); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var link = processor.getLinks().get("Home");
        var home = link.idOf("Home");

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.openContent(\"" + home + "\", 1);"), renderer);
        assertTrue(renderer.contains("Panel$$Renderer.render(new Panel((ReactiveChild) content0), ctx, Boundary.id(0));"), renderer);
        assertTrue(result.generatedSource("Panel$$Renderer").orElseThrow().contains("((Content) self.body).write();"));

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const T_" + home + "_s1 = template("), bundle);
        assertTrue(bundle.contains("body: u.content(1, D_" + home + "_s1, U_" + home + "_s1),"), bundle);
        assertTrue(bundle.contains("u.slot(0, p.body);"), bundle);
    }

    @Test
    void listWithARowComponentThatGetsAContent_writesItInTheRow_andTheRowGivesItInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record TaskData(int id, String title) { }
                class Card implements ReactiveComponent {
                    @State boolean open = true;
                    Ref<TaskData> task;
                    ReactiveChild body;
                    Card(Ref<TaskData> task, ReactiveChild body) { this.task = task; this.body = body; }
                    public ReactiveView render() { return div(a -> a.onClick(() -> open = !open), open ? body : null); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> new Card(task, div(Text.of(task.get().title())))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        var home = processor.getLinks().get("Home").idOf("Home");

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.openContent(\"" + home + "\", 0);"), renderer);
        assertTrue(renderer.contains("Card$$Renderer.render(new Card(ctx.ref(task$, index$0, items$0.size()), (ReactiveChild) content0), ctx, Boundary.key(keys$0.next(task$.id())));"), renderer);

        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const T_" + home + "_i0_s0 = template("), bundle);
        assertTrue(bundle.contains("body: u.row.content(0, D_" + home + "_i0_s0, U_" + home + "_i0_s0),"), bundle);
    }

    @Test
    void linkWithADynamicHref_isMadeSafeOnTheServer_andInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String link = "/tasks";
                    public ReactiveView render() {
                        return ua.danyazero.obsession.api.elements.ReactiveElements.a(it -> it.href(link).onClick(() -> link = "/done"), Text.of("go"));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.urlAttribute(\"href\", self.link);"), renderer);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("urlProperty(e0, \"href\", $link())"), bundle);
    }

    @Test
    void componentWithStateThatIsNotAPage_getsItsRenderer_butNoBundle() {
        var result = Compilation.run(processor, HEADER + CHILD.replace("@ua.danyazero.obsession.api.Page(path = \"/\")", ""));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.generatedSource("Counter$$Renderer").isPresent());
        assertTrue(result.generatedSource("Home$$Renderer").isPresent());
        assertTrue(result.generatedSource("Home$$Page").isEmpty());
        assertTrue(bundles(result).isEmpty(), result.files().toString());
    }

    @Test
    void componentWithoutState_getsNoRendererOfItsOwn() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(new Badge()); }
                }
                class Badge implements ReactiveComponent {
                    public ReactiveView render() { return div(Text.of("new")); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("Home$$Renderer").isPresent());
        assertTrue(result.generatedSource("Badge$$Renderer").isEmpty());
    }

    @Test
    void rowWithoutStateWithAServerHandler_getsARendererOfItsOwn() {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.elements.ReactiveElements.button;
                interface Tasks { void remove(String title); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<String> titles = ReactiveList.of("a", "b");
                    public ReactiveView render() { return div(titles.each(TaskRow::new)); }
                }
                class TaskRow implements ReactiveComponent {
                    Ref<String> title;
                    TaskRow(Ref<String> title) { this.title = title; }
                    void remove(Tasks tasks) { tasks.remove(title.get()); }
                    public ReactiveView render() { return button(it -> it.onClick(this::remove), Text.of(title.get())); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.generatedSource("TaskRow$$Renderer").isPresent(), result.files().toString());
        assertTrue(result.generatedSource("Home$$Page").isPresent(), result.files().toString());
    }

    @Test
    void componentWithoutStateWithALoader_getsARendererOfItsOwn() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(new Clock()); }
                }
                class Clock implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Load void load(java.time.Clock clock) { clock.instant(); }
                    public ReactiveView render() { return div(Text.of("now")); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.generatedSource("Clock$$Renderer").isPresent(), result.files().toString());
        assertTrue(result.generatedSource("Home$$Page").isPresent(), result.files().toString());
    }

    @Test
    void componentWithoutStateThatReadsAStatus_getsARendererOfItsOwn() {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.action.HandlerStatus.*;
                interface Server { void ping(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(new Ping()); }
                }
                class Ping implements ReactiveComponent {
                    void ping(Server server) { server.ping(); }
                    public ReactiveView render() { return div(it -> it.onClick(this::ping), Text.of(isPending(this::ping) ? "..." : "Ping")); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.generatedSource("Ping$$Renderer").isPresent(), result.files().toString());
        assertTrue(result.generatedSource("Home$$Page").isPresent(), result.files().toString());
    }

    @Test
    void ownElementFactory_isAnError_andThePageGetsNoCode() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @ua.danyazero.obsession.api.elements.ElementFactory("textarea")
                    static ReactiveView textarea(ReactiveChild... children) { return null; }
                    public ReactiveView render() { return textarea(new Counter()); }
                }
                class Counter implements ReactiveComponent {
                    @State int n;
                    public ReactiveView render() { return div(Text.of(n)); }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-VIEW-ELEMENT-FACTORY-UNSUPPORTED: The element factory 'textarea' is declared in 'Home'."), result.errors().toString());
        assertTrue(result.generatedSource("Home$$Page").isEmpty());
    }

    @Test
    void pageWithStyles_getsAStylesheet_withTheRulesOfTheInlinedComponents() {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.elements.ReactiveElements.span;
                import ua.danyazero.obsession.api.style.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        return div(a -> a.style(s -> s.color(NamedColor.RED).hover(h -> h.color(NamedColor.BLUE))),
                                new Badge(), Text.of(count));
                    }
                }
                class Badge implements ReactiveComponent {
                    public ReactiveView render() {
                        return span(a -> a.style(s -> s.fontWeight(FontWeight.BOLD)), Text.of("new"));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var hash = processor.getLinks().get("Home").idOf("Home");
        var stylesheets = result.files().stream().filter(it -> it.endsWith(".css")).toList();
        assertEquals(1, stylesheets.size(), result.files().toString());
        assertTrue(stylesheets.getFirst().matches("META-INF/obsession/" + hash + "\\.[0-9a-f]{8}\\.css"), stylesheets.toString());

        var stylesheet = result.resource(stylesheets.getFirst()).orElseThrow();
        assertTrue(stylesheet.contains("{color:red}\n"), stylesheet);
        assertTrue(stylesheet.contains(":hover{color:blue}\n"), stylesheet);
        assertTrue(stylesheet.contains("{font-weight:bold}\n"), stylesheet);

        var file = stylesheets.getFirst().substring("META-INF/obsession/".length());
        assertTrue(result.generatedSource("Home$$Page").orElseThrow().contains("urls.assets() + \"" + file + "\""));
    }

    @Test
    void pages_areWrittenToTheIndex_sortedByThePath() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.style.*;
                @ua.danyazero.obsession.api.Page(path = "/tasks")
                class Tasks implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(a -> a.style(s -> s.color(NamedColor.RED)), Text.of(count)); }
                }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(Text.of(count)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        var entries = PageIndex.read("test", result.resource(PageIndex.FILE).orElseThrow());
        assertEquals(2, entries.size(), entries.toString());

        var home = entries.get(0);
        assertEquals("/", home.path());
        assertEquals("Home", home.page());
        assertEquals("Home$$Page", home.shell());
        assertEquals(List.of(), home.modules());
        assertEquals(null, home.stylesheet());
        assertTrue(result.files().contains("META-INF/obsession/" + home.bundle()), result.files().toString());

        var tasks = entries.get(1);
        assertEquals("/tasks", tasks.path());
        assertTrue(result.files().contains("META-INF/obsession/" + tasks.stylesheet()), result.files().toString());
        assertEquals(home.runtime(), tasks.runtime());
    }

    @Test
    void compilationWithoutPages_writesNoIndex() {
        var result = Compilation.run(processor, HEADER + """
                class Counter implements ReactiveComponent {
                    @State int n;
                    public ReactiveView render() { return div(Text.of(n)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.resource(PageIndex.FILE).isEmpty(), result.files().toString());
    }

    @Test
    void pageWithAHead_writesTheHeadInTheShell_andNotInTheBundle() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.Head;
                import static ua.danyazero.obsession.api.elements.HeadElements.*;
                record Product(String name, String summary) { }
                @ua.danyazero.obsession.api.Page(path = "/product")
                class Shop implements ReactiveComponent {
                    @State Product product = new Product("Lamp", "A lamp");
                    @Head
                    HeadView head() {
                        return headOf(
                            title("Shop | " + product.name()),
                            meta(it -> it.name("description").content(product.summary())),
                            new OpenGraph(product.name())
                        );
                    }
                    public ReactiveView render() { return div(Text.of(product.name())); }
                }
                class OpenGraph implements HeadComponent {
                    String title;
                    OpenGraph(String title) { this.title = title; }
                    public HeadView render() { return headOf(meta(it -> it.property("og:title").content(title))); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var shell = result.generatedSource("Shop$$Page").orElseThrow();
        assertTrue(shell.contains("""
                    private static void head(Shop self, RenderContext ctx) throws IOException {
                        ctx.write(C1);
                        ctx.text("Shop | " + self.product.name());
                        ctx.write(C2);
                        ctx.attribute("content", self.product.summary());
                        ctx.write(C3);
                        ctx.attribute("content", self.product.name());
                        ctx.write(C4);
                    }
                """), shell);
        assertTrue(shell.contains("C2 = Html.bytes(\"</title><meta name=\\\"description\\\"\");"), shell);
        assertTrue(shell.contains("C3 = Html.bytes(\"><meta property=\\\"og:title\\\"\");"), shell);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertFalse(bundle.contains("og:title"), bundle);
        assertTrue(result.generatedSource("OpenGraph$$Renderer").isEmpty());
    }

    static List<Arguments> headValues = List.of(
            argumentSet("null", "new Seo(null)", "String title$ = null;"),
            argumentSet("null in a branch", "on ? new Seo(null) : null", "String title$ = null;"),
            argumentSet("null next to another null", "new Seo(null), new Seo(null)", "String title1$ = null;"),
            argumentSet("int to double", "new Half(count)", "double x$ = self.count;"),
            argumentSet("int to double through a component", "new Outer(count)", "double x$ = self.count;"),
            argumentSet("local variable", "new Local()", "double h$ = 1;")
    );

    @ParameterizedTest
    @FieldSource("headValues")
    void valueOfAnotherTypeInTheHead_isDeclaredWithTheTypeOfItsTarget(String head, String declaration) {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.elements.HeadElements.headOf;
                import static ua.danyazero.obsession.api.elements.HeadElements.meta;
                import ua.danyazero.obsession.api.Head;
                @ua.danyazero.obsession.api.Page(path = "/", title = "Home")
                class Home implements ReactiveComponent {
                    @State int count;
                    @State boolean on;
                    @Head HeadView head() { return headOf(%s); }
                    public ReactiveView render() { return div(); }
                }
                class Seo implements HeadComponent {
                    String title;
                    Seo(String title) { this.title = title; }
                    public HeadView render() { return headOf(meta(it -> it.content(title == null ? "Tasks" : title.trim()))); }
                }
                class Half implements HeadComponent {
                    double x;
                    Half(double x) { this.x = x; }
                    public HeadView render() { return headOf(meta(it -> it.content(x / 2 > 0.4 ? "yes" : "no"))); }
                }
                class Outer implements HeadComponent {
                    double x;
                    Outer(double x) { this.x = x; }
                    public HeadView render() { return headOf(new Half(x)); }
                }
                class Local implements HeadComponent {
                    public HeadView render() {
                        double h = 1;
                        return headOf(meta(it -> it.content(h / 2 > 0.4 ? "yes" : "no")));
                    }
                }
                """.formatted(head));

        assertEquals(List.of(), result.errors());
        var shell = result.generatedSource("Home$$Page").orElseThrow();
        assertTrue(shell.contains(declaration), shell);
    }

    @Test
    void serverHandler_getsItsActionsClass_theActionIndex_andACallInTheBundle() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                interface Notes { int add(String text); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String draft = "";
                    @State int total;
                    public ReactiveView render() {
                        return div(it -> it.onClick(this::add), div(it -> it.onClick(this::add), Text.of(total)));
                    }
                    void add(Notes notes) {
                        var id = notes.add(draft);
                        total = id;
                        draft = "";
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var actions = result.generatedSource("Home$$Actions").orElseThrow();
        assertEquals(1, actions.split("\\$invoke\\)").length - 1, actions);
        assertTrue(actions.contains("return notes$.add(draft$);"), actions);

        var hash = processor.getLinks().get("Home").idOf("Home");
        assertEquals(List.of(new ActionIndex.Entry(hash, "Home$$Actions")),
                ActionIndex.read("test", result.resource(ActionIndex.FILE).orElseThrow()));

        var name = actions.substring(actions.indexOf("Map.entry(\"") + 11, actions.indexOf("\", Home$$Actions::"));
        assertTrue(name.matches("add\\$[a-z][a-z2-7]{5}"), name);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertEquals(1, bundle.split("const status\\$add = queue\\.status\\(\"add\"\\);").length - 1, bundle);
        assertTrue(bundle.contains("await call(status$add, \"" + hash + "\", [\n"), bundle);
        assertTrue(bundle.contains("{ action: \"" + name + "\", args: () => ({ draft: $draft() }), writes: [\"id\"] }"), bundle);
        assertEquals(2, bundle.split("queue\\(status\\$add, async \\(\\) => \\{").length - 1, bundle);
    }

    @Test
    void serverHandlerThatWritesABoundField_writesTheStateOfEachParentThatGaveIt() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                interface Names { String load(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Profile implements ReactiveComponent {
                    @State String name = "";
                    public ReactiveView render() { return div(new NameField(name), new NameField(name), Text.of("Hello, " + name)); }
                }
                class NameField implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound String value;
                    NameField(String value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(this::load), Text.of(value)); }
                    void load(Names names) { value = names.load(); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("NameField$$Actions").orElseThrow().contains("return names$.load();"));
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertEquals(2, bundle.split("value: \\$name,").length - 1, bundle);
        assertTrue(bundle.contains("writes: [\"value\"]"), bundle);
        assertTrue(bundle.matches("(?s).*p\\.value\\(v\\$\\d+_0\\.set\\.value\\);.*"), bundle);
    }

    @Test
    void componentOfARowItem_isGivenToABoundField_asAPlaceOfTheRow() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                interface Titles { String load(); }
                record TaskData(int id, String title) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, TaskRow::new), tasks.each(TaskData::id, task -> div(new TitleField(task.get().title()))));
                    }
                }
                class TaskRow implements ReactiveComponent {
                    final Ref<TaskData> task;
                    @State boolean open;
                    TaskRow(Ref<TaskData> task) { this.task = task; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> open = !open), new TitleField(task.get().title())); }
                }
                class TitleField implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound String value;
                    @State int edits;
                    TitleField(String value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(this::load), Text.of(value + edits)); }
                    void load(Titles titles) { value = titles.load(); edits++; }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("TaskRow$$Renderer").orElseThrow()
                .contains("TitleField$$Renderer.render(new TitleField(self.task.get().title()), ctx, Boundary.id(0));"));
        assertTrue(result.generatedSource("Home$$Renderer").orElseThrow()
                .contains("TitleField$$Renderer.render(new TitleField(task$.title()), ctx, Boundary.id(0));"));
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("value: itemPlace(p.task(), \"title\"),"), bundle);
        assertTrue(bundle.contains("value: itemPlace(task$, \"title\"),"), bundle);
        assertTrue(bundle.matches("(?s).*p\\.value\\(v\\$\\d+_0\\.set\\.value\\);.*"), bundle);
    }

    @Test
    void componentThatWritesAComponentOfARowItem_isInlined_andChangesTheItemOfTheRow() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                record Meta(String note, int views) { }
                record TaskData(int id, String title, Meta meta, int count) { }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<TaskData> tasks;
                    public ReactiveView render() {
                        return div(tasks.each(TaskData::id, task -> div(new Title(task.get().title()), new Counter(task.get().count()),
                                new Views(task.get().meta().views()), new Whole(task.get()))));
                    }
                }
                class Title implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound String value;
                    Title(String value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> value = value + "!"), Text.of(value)); }
                }
                class Counter implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound int value;
                    Counter(int value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> { value += 2; int before = value++; }), Text.of(value)); }
                }
                class Views implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound int value;
                    Views(int value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> value = 0), Text.of(value)); }
                }
                class Whole implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound TaskData value;
                    Whole(TaskData value) { this.value = value; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> value = new TaskData(value.id(), "", value.meta(), 0)), Text.of(value.title())); }
                }
                """);

        assertEquals(List.of(), result.errors());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertFalse(bundle.contains("u.component("), bundle);
        assertTrue(bundle.contains("task$.patch({ title: task$.value().title + \"!\" });"), bundle);
        assertTrue(bundle.contains("task$.patch({ count: (task$.value().count + 2) | 0 });"), bundle);
        assertTrue(bundle.contains("let before$ = postIntStep(itemPlace(task$, \"count\"), 1);"), bundle);
        assertTrue(bundle.contains("task$.patch({ meta: { ...nonNull(task$.value().meta), views: 0 } });"), bundle);
        assertTrue(bundle.contains("task$.replace({ id: task$.value().id, title: \"\", meta: task$.value().meta, count: 0 });"), bundle);
        assertTrue(bundle.contains("text(e2, nonNull(task$.value().meta).views);"), bundle);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Text.of(count++)", "Text.of(count = 1)", "Text.of(name += \"!\")", "Text.of(--value)"})
    void writeInRender_isReported_atTheWrite(String child) throws IOException {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    @State String name = "";
                    public ReactiveView render() { return div(new Field(count), Text.of(name)); }
                }
                class Field implements ReactiveComponent {
                    @ua.danyazero.obsession.api.Bound int value;
                    @State int count;
                    @State String name = "";
                    Field(int value) { this.value = value; }
                    public ReactiveView render() { return div(%s); }
                }
                """.formatted(child));

        assertEquals(1, result.errors().size(), result.errors().toString());
        var write = child.substring("Text.of(".length(), child.length() - 1);
        assertTrue(result.errors().getFirst().startsWith("OBS-VALUE-WRITE-OUTSIDE-HANDLER: '" + write + "' changes a value"), result.errors().toString());
    }

    @Test
    void voidElementWithAChild_isAnErrorOfJavac_andNotOfTheProcessor() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.elements.ReactiveElements.br;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(br(Text.of("a"))); }
                }
                """);

        assertFalse(result.errors().isEmpty());
    }

    @Test
    void severalStyleFieldsInOneStyleCall_areMerged_andTheLaterOneWins() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.style.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State boolean done;
                    final Style ROW = s -> s.color(NamedColor.RED).fontWeight(FontWeight.BOLD);
                    final Style DONE = s -> s.when(done, st -> st.color(NamedColor.BLUE));
                    public ReactiveView render() {
                        return div(a -> a.style(ROW, DONE), Text.of("task"));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        var stylesheet = result.resource(result.files().stream().filter(it -> it.endsWith(".css")).findFirst().orElseThrow()).orElseThrow();
        assertTrue(stylesheet.contains("{font-weight:bold}\n"), stylesheet);
        assertTrue(stylesheet.contains("{color:red}\n"), stylesheet);
        assertTrue(stylesheet.contains("{color:blue}\n"), stylesheet);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.matches("(?s).*property\\(e0, \"className\", \"o\\w+\" \\+ \\(\\$done\\(\\) \\? \" o\\w+\" : \" o\\w+\"\\)\\)\\);.*"), bundle);
    }

    @Test
    void styleWithoutAStyle_isReported() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return div(a -> a.style(), Text.of("task")); }
                }
                """);

        assertEquals(List.of("OBS-VIEW-STYLE-EMPTY: 'a.style()' gives no style. Give it one or more styles, for example "
                + "'style(ROW)' or 'style(ROW, DONE)'. When there are more styles, the later style wins for the same property."),
                result.errors());
    }

    @Test
    void statusOfAServerHandler_isReadFromTheQueueInTheBundle_andIsIdleInTheRenderer() throws IOException {
        var result = Compilation.run(processor, HEADER + """
                import static ua.danyazero.obsession.api.action.HandlerStatus.*;
                interface Notes { int add(String text); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String draft = "";
                    public ReactiveView render() {
                        return div(it -> it.onClick(this::add),
                                Text.of(isPending(this::add) ? "Saving" : "Save"),
                                Text.of(errorOf(this::add)));
                    }
                    void add(Notes notes) {
                        notes.add(draft);
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const status$add = queue.status(\"add\");\n"), bundle);
        assertTrue(bundle.contains("u.listen(e0, \"click\", queue(status$add, async () => {\n"), bundle);
        assertTrue(bundle.contains("u.text(0, () => status$add.pending() ? \"Saving\" : \"Save\");\n"), bundle);
        assertTrue(bundle.contains("u.text(1, () => status$add.error());\n"), bundle);
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.text(false ? \"Saving\" : \"Save\");\n"), renderer);
        assertTrue(renderer.contains("ctx.text(((String) null));\n"), renderer);
    }

    @Test
    void query_runsInTheRendererOfItsComponent_andInTheBrowser_withTheSameAction() throws IOException {
        var processor = new ObsessionProcessor();
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.query.Query;
                interface Stock { int left(String shop, long id); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String shop = "main";
                    public ReactiveView render() { return div(new Product(shop, 7)); }
                }
                class Product implements ReactiveComponent {
                    String shop;
                    long id;
                    final Query<Integer> left = Query.of((Stock stock) -> stock.left(shop, id)).debounce("300ms").enabled(() -> id > 0);
                    Product(String shop, long id) { this.shop = shop; this.id = id; }
                    public ReactiveView render() { return div(Text.of("x")); }
                }
                """);

        assertEquals(List.of(), result.errors());
        var actions = result.generatedSource("Product$$Actions").orElseThrow();
        var action = actions.substring(actions.indexOf("left$"), actions.indexOf("\", Product$$Actions::"));
        var renderer = result.generatedSource("Product$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.query(\"Product.left\", self.left, () -> self.id > 0, () -> Product$$Actions." + action
                + "(ctx.dependency(Stock.class), self.shop, self.id));"), renderer);
        var hash = processor.getLinks().get("Home").idOf("Product");
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const query$left = u.query(\"left\", \"" + hash + "\", \"" + action
                + "\", () => ({ shop: p.shop(), id: p.id() }), { debounce: 300, enabled: () => p.id() > 0 });"), bundle);
    }

    @Test
    void componentWithoutAPage_getsItsActionsClass_andACompilationWithoutServerHandlers_writesNoActionIndex() {
        var withActions = Compilation.run(processor, HEADER + """
                interface Notes { void clear(); }
                class Counter implements ReactiveComponent {
                    @State int n;
                    public ReactiveView render() { return div(it -> it.onClick((Notes notes) -> notes.clear()), Text.of(n)); }
                }
                """);
        var without = Compilation.run(new ObsessionProcessor(), HEADER + COUNTER);

        assertEquals(List.of(), withActions.errors());
        assertTrue(withActions.generatedSource("Counter$$Actions").isPresent(), withActions.files().toString());
        assertTrue(without.resource(ActionIndex.FILE).isEmpty(), without.files().toString());
    }

    private static String selectedHandler(String view) {
        return """
                import ua.danyazero.obsession.api.action.BrowserHandler;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Form(() -> count++, () -> count--), Text.of(count)); }
                }
                class Form implements ReactiveComponent {
                    @State boolean editing;
                    BrowserHandler save;
                    BrowserHandler edit;
                    Form(BrowserHandler save, BrowserHandler edit) { this.save = save; this.edit = edit; }
                    void toggle() { editing = !editing; }
                    public ReactiveView render() { var seen = editing; return div(it -> %s); }
                }
                class Child implements ReactiveComponent {
                    BrowserHandler clear;
                    Child(BrowserHandler clear) { this.clear = clear; }
                    public ReactiveView render() { return div(it -> it.onClick(clear), Text.of("x")); }
                }
                """.formatted(view);
    }

    private static String body(String bundle) {
        return bundle.substring(bundle.indexOf("const D_"));
    }

    private static String referencedCallback(String type, String argument, String state, String event, String inner) {
        return """
                import ua.danyazero.obsession.api.dom.HTMLElement;
                import ua.danyazero.obsession.api.action.*;
                interface Notes { void clear(); }
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Child(%2$s), Text.of(count)); }
                    void wipe(Notes notes) { notes.clear(); count = 0; }
                }
                class Child implements ReactiveComponent {
                    %3$s
                    %1$s save;
                    Child(%1$s save) { this.save = save; }
                    public ReactiveView render() { %4$sreturn div(it -> it.onClick(%5$s), new Inner(%6$s)); }
                }
                class Inner implements ReactiveComponent {
                    @State int n;
                    %1$s send;
                    Inner(%1$s send) { this.send = send; }
                    public ReactiveView render() { return div(it -> it.onClick(send), Text.of(n)); }
                }
                """.formatted(type, argument, state, read(state), event, inner);
    }

    private static String bundleOfActions(String event, String clear, String send) {
        return bundleOfActions(event, clear, send, "@State int clicks;");
    }

    private static String bundleOfActions(String event, String clear, String send, String state) {
        var result = Compilation.run(new ObsessionProcessor(), HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<String> list;
                    public ReactiveView render() {
                        return div(it -> %s, new Child(%s, %s), div(list.each(x -> new Child(x::remove, x::update))));
                    }
                }
                class Child implements ReactiveComponent {
                    %s
                    Runnable clear;
                    java.util.function.Consumer<String> send;
                    Child(Runnable clear, java.util.function.Consumer<String> send) { this.clear = clear; this.send = send; }
                    public ReactiveView render() { %sreturn div(it -> it.onClick(() -> { clear.run(); send.accept("a"); }), Text.of("x")); }
                }
                """.formatted(event, clear, send, state, read(state)));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        return result.resource(bundles(result).getFirst()).orElseThrow();
    }

    private static String returningCallback(String type, String argument, String state, String attribute) {
        return """
                import java.util.function.*;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    @State Integer boxed;
                    @State ReactiveList<Integer> list;
                    int following() { return count + 1; }
                    public ReactiveView render() { return div(new Child(count, %s, n -> count = n), Text.of(count)); }
                }
                class Child implements ReactiveComponent {
                    %s
                    %s next;
                    IntConsumer show;
                    Child(int count, %s next, IntConsumer show) { this.count = count; this.next = next; this.show = show; }
                    public ReactiveView render() { return div(it -> %s, Text.of(count)); }
                }
                """.formatted(argument, state, type, type, attribute);
    }

    static List<Arguments> nullProps = List.of(
            argumentSet("text", "String", "x == null ? 0 : x.length()", "String x$ = null;"),
            argumentSet("text without a check", "String", "x.trim()", "String x$ = null;"),
            argumentSet("boxed number", "Integer", "x == null ? 0 : x + 1", "Integer x$ = null;"),
            argumentSet("record", "Item", "x == null ? \"\" : x.name()", "Item x$ = null;"),
            argumentSet("list", "ReactiveList<Item>", "x == null ? 0 : x.where(i -> i.id() > 1).size()", "ReactiveList<Item> x$ = null;")
    );

    @ParameterizedTest
    @FieldSource("nullProps")
    void nullProp_keepsItsType(String type, String text, String declaration) {
        for (var home : List.of("div(new Child(null))", "div(on ? new Child(null) : null)", "div(items.each(Item::id, i -> new Child(null)))")) {
            var plain = Compilation.run(new ObsessionProcessor(), HEADER + nullProp(home, "", type, text));
            var withState = Compilation.run(new ObsessionProcessor(), HEADER + nullProp(home, "@State int n;", type, text));

            assertEquals(List.of(), plain.errors());
            assertEquals(List.of(), withState.errors());
            var renderer = plain.generatedSource("Home$$Renderer").orElseThrow();
            assertTrue(renderer.contains(declaration), renderer);
            assertTrue(withState.generatedSource("Home$$Renderer").orElseThrow().contains("new Child(null)"));
        }
    }

    @Test
    void nullList_isNullOnTheServerAndInTheBrowser() {
        var result = Compilation.run(processor, HEADER + nullProp("div(new Child(null), new Child(on ? items : null))", "", "ReactiveList<Item>", "y == null ? 0 : y.size()")
                .replace("return div(Text", "var y = x; return div(Text"));

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ReactiveList<Item> y$ = x$;"), renderer);
        assertTrue(renderer.contains("ctx.text(y$ == null ? 0 : y$.size());"), renderer);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("const y$ = u.computed(() => x$());"), bundle);
        assertTrue(bundle.contains("y$() === null ? 0 : nonNull(y$()).length"), bundle);
    }

    @Test
    void listState_canBeNull_andAReadOfItIsCheckedInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                import ua.danyazero.obsession.api.list.ReactiveList;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Item> found;
                    public ReactiveView render() {
                        return div(
                                div(it -> it.onClick(() -> found = null), Text.of("Clear")),
                                found == null ? div(Text.of("Search")) : div(found.each(Item::id, i -> div(Text.of(i.get().id())))),
                                Text.of(found == null ? 0 : found.where(i -> i.id() > 1).size()));
                    }
                }
                record Item(int id) { }
                """);

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("for (Item i$ : self.found) {"), renderer);
        assertTrue(renderer.contains("ctx.text(self.found == null ? 0 : self.found.where(i$ -> i$.id() > 1).size());"), renderer);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$found(null)"), bundle);
        assertTrue(bundle.contains("() => nonNull($found()), (i$) => i$.id"), bundle);
        assertTrue(bundle.contains("$found() === null ? 0 : query(nonNull($found()), [where((i$) => i$.id > 1)]).length"), bundle);
    }

    static List<Arguments> convertedValues = List.of(
            argumentSet("int literal to double", "div(new Half(1))", "double x$ = 1;"),
            argumentSet("int to double", "div(new Half(count))", "double x$ = self.count;"),
            argumentSet("int to double in the assignment of the field", "div(new Seconds(count))", "double x$ = self.count;"),
            argumentSet("through a component that only passes the prop on", "div(new Outer(count))", "double x$ = self.count;"),
            argumentSet("in a row", "div(items.each(Item::id, i -> new Half(i.get().id())))", "double x$ = i$.id();"),
            argumentSet("int to long", "div(new Micros(count))", "long x$ = self.count;"),
            argumentSet("int to Integer", "div(new Boxed(5))", "Integer x$ = 5;"),
            argumentSet("Integer to int", "div(new Plain(boxed))", "int x$ = self.boxed;"),
            argumentSet("local variable", "div(new Local(count))", "double h$ = 1;")
    );

    @ParameterizedTest
    @FieldSource("convertedValues")
    void valueOfAnotherType_isDeclaredWithTheTypeOfItsTarget(String home, String declaration) {
        var result = Compilation.run(processor, HEADER + conversions(home));

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains(declaration), renderer);
    }

    @Test
    void valueOfTheSameType_isPutInPlaceOfTheProp() {
        var result = Compilation.run(processor, HEADER + conversions("div(new Plain(count))"));

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.text(self.count / 2);"), renderer);
    }

    private static String conversions(String home) {
        return """
                import ua.danyazero.obsession.api.list.ReactiveList;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    @State Integer boxed;
                    @State ReactiveList<Item> items;
                    public ReactiveView render() { return %s; }
                }
                record Item(int id) { }
                class Half implements ReactiveComponent {
                    double x;
                    Half(double x) { this.x = x; }
                    public ReactiveView render() { return div(Text.of(x / 2 > 0.4 ? "yes" : "no")); }
                }
                class Seconds implements ReactiveComponent {
                    double x;
                    Seconds(int x) { this.x = x; }
                    public ReactiveView render() { return div(Text.of(x / 2 > 0.4 ? "yes" : "no")); }
                }
                class Outer implements ReactiveComponent {
                    double x;
                    Outer(double x) { this.x = x; }
                    public ReactiveView render() { return div(new Half(x)); }
                }
                class Micros implements ReactiveComponent {
                    long x;
                    Micros(long x) { this.x = x; }
                    public ReactiveView render() { return div(Text.of(x * 1000000 > 5 ? "yes" : "no")); }
                }
                class Boxed implements ReactiveComponent {
                    Integer x;
                    Boxed(Integer x) { this.x = x; }
                    public ReactiveView render() { return div(Text.of(x.equals(5) ? "yes" : "no")); }
                }
                class Plain implements ReactiveComponent {
                    int x;
                    Plain(int x) { this.x = x; }
                    public ReactiveView render() { return div(Text.of(x / 2)); }
                }
                class Local implements ReactiveComponent {
                    int x;
                    Local(int x) { this.x = x; }
                    public ReactiveView render() {
                        double h = 1;
                        return div(Text.of(h / 2 > 0.4 ? x : 0));
                    }
                }
                """.formatted(home);
    }

    private static String nullProp(String home, String state, String type, String text) {
        return """
                import ua.danyazero.obsession.api.list.ReactiveList;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State boolean on;
                    @State ReactiveList<Item> items;
                    public ReactiveView render() { return %s; }
                }
                record Item(int id, String name) { }
                class Child implements ReactiveComponent {
                    %s
                    %s x;
                    Child(%s x) { this.x = x; }
                    public ReactiveView render() { %sreturn div(Text.of(%s)); }
                }
                """.formatted(home, state, type, type, read(state), text);
    }

    private static String optionalHandler(String argument, String state) {
        return """
                import ua.danyazero.obsession.api.action.BrowserHandler;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(new Child(%s), Text.of(count)); }
                }
                class Child implements ReactiveComponent {
                    %s
                    BrowserHandler clear;
                    Child(BrowserHandler clear) { this.clear = clear; }
                    public ReactiveView render() {
                        %sreturn div(div(it -> it.onClick((clear)), Text.of("a")),
                                div(it -> it.onClick(() -> { if (clear != null) clear.accept(); }), Text.of("b")));
                    }
                }
                """.formatted(argument, state, read(state));
    }

    static List<Arguments> unsetProps = List.of(
            argumentSet("text", "String x;", "x", "String x$ = null;", "x: () => null,"),
            argumentSet("int", "int x;", "x", "int x$ = 0;", "x: () => 0,"),
            argumentSet("long", "long x;", "\"\" + x", "long x$ = 0;", "x: () => 0,"),
            argumentSet("double", "double x;", "x / 2 > 0.4 ? 1 : 0", "double x$ = 0;", "x: () => 0,"),
            argumentSet("char", "char x;", "\"\" + x", "char x$ = (char) 0;", "x: () => \"\\u0000\","),
            argumentSet("boolean", "boolean x;", "x ? 1 : 0", "boolean x$ = false;", "x: () => false,"),
            argumentSet("boxed number", "Integer x;", "x == null ? 1 : x", "Integer x$ = null;", "x: () => null,"),
            argumentSet("list", "ReactiveList<Item> x;", "x == null ? 0 : x.size()", "ReactiveList<Item> x$ = null;", "x: () => null,"),
            argumentSet("text with an initializer", "String x = \"none\";", "x", "String x$ = \"none\";", "x: () => \"none\","),
            argumentSet("double with an int initializer", "double x = 1;", "x / 2 > 0.4 ? 1 : 0", "double x$ = 1;", "x: () => 1,")
    );

    @ParameterizedTest
    @FieldSource("unsetProps")
    void propThatTheConstructorDoesNotSet_hasTheValueOfItsField(String field, String text, String declaration, String given) {
        for (var home : List.of("div(new Child(\"a\"))", "div(on ? new Child(\"a\") : null)", "div(items.each(Item::id, i -> new Child(\"a\")))")) {
            var plain = Compilation.run(new ObsessionProcessor(), HEADER + unsetProp(home, "", field, text));
            var withState = Compilation.run(new ObsessionProcessor(), HEADER + unsetProp(home, "@State int n;", field, text));

            assertEquals(List.of(), plain.errors());
            assertEquals(List.of(), withState.errors());
            var renderer = plain.generatedSource("Home$$Renderer").orElseThrow();
            assertTrue(renderer.contains(declaration), renderer);
            assertTrue(withState.generatedSource("Home$$Renderer").orElseThrow().contains("new Child(\"a\")"));
            var bundle = withState.resource(bundles(withState).getFirst()).orElseThrow();
            assertTrue(bundle.contains(given), bundle);
        }
    }

    @Test
    void handlerThatTheConstructorDoesNotSet_isNull() {
        for (var state : List.of("", "@State int n;")) {
            var code = optionalHandler("", state).replace("Child(BrowserHandler clear) {", "Child() { }\n    Child(BrowserHandler clear) {");
            var result = Compilation.run(new ObsessionProcessor(), HEADER + code);

            assertEquals(List.of(), result.errors());
            var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
            assertEquals(!state.isEmpty(), bundle.contains("clear: null,"), bundle);
        }
    }

    @Test
    void propThatNeitherTheConstructorSetsNorTheViewReads_isNotGiven() {
        var result = Compilation.run(processor, HEADER + unsetProp("div(new Child(\"a\"))", "@State int n;", "Object x = new Object();", "label"));

        assertEquals(List.of(), result.errors());
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertFalse(bundle.contains("x: "), bundle);
    }

    @Test
    void initializerOfAnUnsetProp_thatCannotRunInTheBrowser_isReported() {
        var field = Compilation.run(new ObsessionProcessor(), HEADER + unsetProp("div(new Child(\"a\"))", "", "String x = label;", "x"));
        var list = Compilation.run(new ObsessionProcessor(), HEADER + unsetProp("div(new Child(\"a\"))", "", "ReactiveList<Item> x = ReactiveList.of();", "x.size()"));

        assertTrue(field.errors().toString().contains("OBS-COMPONENT-STATE-INIT-READS-FIELD"), field.errors().toString());
        assertTrue(list.errors().toString().contains("OBS-VALUE-LIST-WITHOUT-OWNER"), list.errors().toString());
    }

    private static String unsetProp(String home, String state, String field, String text) {
        var type = field.substring(0, field.indexOf(" x"));
        return """
                import ua.danyazero.obsession.api.list.ReactiveList;
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State boolean on;
                    @State ReactiveList<Item> items;
                    public ReactiveView render() { return %s; }
                }
                record Item(int id, String name) { }
                class Child implements ReactiveComponent {
                    %s
                    String label;
                    %s
                    Child(String label) { this.label = label; }
                    Child(String label, %s x) { this.label = label; this.x = x; }
                    public ReactiveView render() { %sreturn div(Text.of(label), Text.of(%s)); }
                }
                """.formatted(home, state, field, type, read(state), text);
    }

    @Test
    void stateThatTheViewDoesNotUse_isNeitherWrittenByTheServerNorCreatedInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                @ua.danyazero.obsession.api.Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int shown;
                    @State int written;
                    @State int unused = 7;
                    public ReactiveView render() { return div(it -> it.onClick(() -> this.written = 1), Text.of(shown)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("s.state(\"shown\", self.shown);"), renderer);
        assertTrue(renderer.contains("s.state(\"written\", self.written);"), renderer);
        assertFalse(renderer.contains("unused"), renderer);
        var bundle = result.resource(bundles(result).getFirst()).orElseThrow();
        assertTrue(bundle.contains("$written(1);"), bundle);
        assertFalse(bundle.contains("unused"), bundle);
    }

    private static String read(String state) {
        if (state.isEmpty()) return "";

        return "var seen = " + state.substring(state.lastIndexOf(' ') + 1, state.length() - 1) + "; ";
    }

    private static List<String> bundles(Compilation result) {
        return result.files().stream()
                .filter(it -> it.startsWith("META-INF/obsession/") && it.endsWith(".js"))
                .sorted()
                .toList();
    }
}
