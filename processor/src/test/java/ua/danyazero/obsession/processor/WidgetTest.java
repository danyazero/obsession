package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.runtime.PageIndex;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class WidgetTest {

    private static final String IMPORTS = """
            package app;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import java.util.*;
            import java.util.function.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.dom.*;
            import ua.danyazero.obsession.api.js.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            """;

    private static final String POINT = IMPORTS + "public record Point(String label, double value) { }\n";

    private static final String CHARTS = IMPORTS + """
            @JsModule("acme-charts/charts.js")
            public final class Charts {
                enum Kind { LINE, PIE }
                @JsFunction static native Widget draw(HTMLElement el, Kind kind, List<Point> data, IntConsumer onSelect);
                @JsFunction static native Widget clock(HTMLElement el);
                @JsFunction static native Line line(HTMLElement el, List<Point> data);
            }
            """;

    private static final String LINE = IMPORTS + "public interface Line extends Widget { String imageUri(); void reset(); }\n";

    private static final String PIE_CHART = IMPORTS + """
            public class PieChart implements ReactiveComponent {
                final List<Point> data;
                final IntConsumer onSelect;
                public PieChart(List<Point> data, IntConsumer onSelect) { this.data = data; this.onSelect = onSelect; }
                public ReactiveView render() {
                    return div(it -> it.cls("acme-chart").mount(
                            el -> Charts.draw(el, Charts.Kind.PIE, data, index -> onSelect.accept(index))),
                            Text.of("Loading"));
                }
            }
            """;

    @Test
    void chartOfALibrary_isMountedInThePage_withTheStateAndTheHandlerOfThePage() {
        var result = compile("""
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State List<Point> sales;
                    @State String selected = "";
                    public ReactiveView render() {
                        return div(new PieChart(sales, index -> selected = "Selected #" + index), p(Text.of(selected)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = bundleOf(result);
        assertTrue(bundle.contains("import { draw as _x0 } from \"./js/acme-charts/charts.js\";\n"), bundle);
        assertTrue(bundle.contains("""
                  u.mount(e0, _x0, () => ["PIE", $sales(), (index1$) => {
                    startBatch();
                    try {
                      ((index$) => {
                        $selected("Selected #" + index$);
                      })(index1$);
                    } finally {
                      endBatch();
                    }
                  }]);
                """), bundle);
        var page = result.generatedSource("app.Home$$Renderer").orElseThrow();
        assertTrue(page.contains("o:id=\\\"0\\\">Loading</div>"), page);
        assertEquals(List.of("acme-charts/charts.js"), PageIndex.read("test", result.resource(PageIndex.FILE).orElseThrow()).getFirst().modules());
    }

    @Test
    void widgetInABranchAndInARow_isMountedInItsUnit() {
        var result = compile("""
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State boolean open;
                    @State ReactiveList<String> names = ReactiveList.of("a");
                    public ReactiveView render() {
                        return div(
                                open ? section(it -> it.mount(el -> Charts.clock(el))) : null,
                                ul(names.each(name -> li(it -> it.mount(el -> Charts.clock(el))))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(2, bundleOf(result).split("u\\.mount\\(e0, _x0, \\(\\) => \\[]\\);", -1).length - 1, bundleOf(result));
    }

    @Test
    void exportOfAChart_callsTheWidget_andGivesTheResultToTheServer() {
        var result = compile("""
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State List<Point> sales;
                    @State String image = "";
                    @State boolean open;
                    final WidgetRef<Line> chart = new WidgetRef<>();
                    public ReactiveView render() {
                        return div(
                                open ? div(it -> it.mount(chart, el -> Charts.line(el, sales))) : null,
                                button(it -> it.onClick(this::export), Text.of("Export")),
                                button(it -> it.onClick(() -> { if (chart.get() != null) { chart.get().reset(); } }), Text.of("Reset")));
                    }
                    void export(Images images) {
                        image = chart.get().imageUri();
                        images.save(image);
                    }
                }
                interface Images { void save(String uri); }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = bundleOf(result);
        assertTrue(bundle.contains("  const widget$chart = u.widget();\n"), bundle);
        assertTrue(bundle.contains("u.mount(e0, _x0, () => [$sales()], widget$chart);"), bundle);
        assertTrue(bundle.contains("$image(nonNull(widget$chart.get()).imageUri() ?? null);"), bundle);
        assertTrue(bundle.contains("if (widget$chart.get() !== null) {"), bundle);
        assertTrue(bundle.contains("nonNull(widget$chart.get()).reset();"), bundle);
        assertFalse(result.generatedSource("app.Home$$Renderer").orElseThrow().contains("chart"));
    }

    @Test
    void componentWithAWidgetRef_hasItsOwnReferenceInEachRow() {
        var result = compile("""
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State ReactiveList<Point> sales;
                    public ReactiveView render() { return ul(sales.each(Point::label, it -> new Row(it.get().label()))); }
                }
                class Row implements ReactiveComponent {
                    @State String image = "";
                    final WidgetRef<Line> chart = new WidgetRef<>();
                    final String label;
                    Row(String label) { this.label = label; }
                    public ReactiveView render() {
                        return li(it -> it.id(label), div(it -> it.mount(chart, el -> Charts.line(el, null))),
                                button(it -> it.onClick(() -> image = chart.get().imageUri()), Text.of(image)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(1, bundleOf(result).split("const widget\\$chart = u\\.widget\\(\\);", -1).length - 1, bundleOf(result));
    }

    @Test
    void reactiveList_isGivenAsAListToTheLibrary_toTheServer_andToAState() {
        var result = compile("""
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    record Group(String name, ReactiveList<Point> points) { }
                    @State ReactiveList<Point> sales = ReactiveList.of(new Point("May", 3));
                    @State ReactiveList<Group> groups;
                    @State List<Point> kept;
                    public ReactiveView render() {
                        return div(
                                section(it -> it.mount(el -> Charts.line(el, sales.where(p -> p.value() > 1).toList()))),
                                ul(groups.each(Group::name, group -> li(it -> it.mount(el -> Charts.line(el, group.get().points().toList()))))),
                                new PieChart(sales.toList(), index -> kept = sales.toList()),
                                button(it -> it.onClick((Reports reports) -> reports.save(sales.toList())), Text.of("Save")));
                    }
                }
                interface Reports { void save(List<Point> points); }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var bundle = bundleOf(result);
        assertTrue(bundle.contains("u.mount(e0, _x1, () => [query(nonNull($sales()), [where((p$) => p$.value > 1)])]);"), bundle);
        assertTrue(bundle.contains("u.mount(e0, _x1, () => [nonNull(group$.value().points)]);"), bundle);
        assertTrue(bundle.contains("u.mount(e1, _x0, () => [\"PIE\", nonNull($sales()), (index1$) => {"), bundle);
        assertTrue(bundle.contains("$kept(nonNull($sales()));"), bundle);
        var actions = result.generatedSource("app.Home$$Actions").orElseThrow();
        assertTrue(actions.contains("reports$.save(sales$.toList())"), actions);
    }

    @Test
    void dynamicChildOfAnElementWithAWidget_isAnError_atTheChild() {
        var result = compile("""
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State String text = "";
                    public ReactiveView render() {
                        return div(it -> it.mount(el -> Charts.clock(el)), Text.of("a"), Text.of(text));
                    }
                }
                """);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-JS-WIDGET-CHILD: "), result.errors().getFirst());
        assertTrue(result.errors().getFirst().contains("this child: Text.of(text)."), result.errors().getFirst());
    }

    @Test
    void wrongMethodOfAWidget_isAnError_withoutAPageThatUsesIt() {
        var result = Compilation.run(new ObsessionProcessor(), IMPORTS + "interface Chart extends Widget { Object data(); }");

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("OBS-JS-WIDGET-METHOD-RESULT: Method 'data' of the widget 'Chart'"), result.errors().getFirst());
    }

    private static Compilation compile(String home) {
        return Compilation.runAndCompile(new ObsessionProcessor(), Map.of(
                "app/Point", POINT, "app/Charts", CHARTS, "app/Line", LINE, "app/PieChart", PIE_CHART, "app/Home", IMPORTS + home));
    }

    private static String bundleOf(Compilation result) {
        var file = result.files().stream().filter(it -> it.endsWith(".js")).findFirst().orElseThrow();

        return result.resource(file).orElseThrow();
    }
}
