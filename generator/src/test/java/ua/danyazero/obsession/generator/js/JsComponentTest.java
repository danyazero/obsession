package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.generator.names.UnitName;
import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JsComponentTest {

    private static final Position AT = Position.NONE;
    private static final JsExport LINE = new JsExport("acme/charts.js", "line");
    private static final TypeRef TASKS = TypeRef.reactiveList(TypeRef.declared("app", "Task"));

    @Test
    void counter_printsItsDescriptor_itsSignal_itsEvent_andAnEffectForItsText() {
        var component = component("app.Counter", List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), null)));
        var count = variable("count", VariableKind.STATE);
        var unit = unit("app.Counter", new BoundElement("button", TagKind.NORMAL, new Address(0),
                List.of(), List.of(click(new AssignmentExpression(count, binary(count, BinaryOperator.ADD, integer(1)), AT))), List.of(), null, List.of(),
                binary(string("n="), BinaryOperator.ADD, count)));
        var imports = new Imports(RuntimeFixture.MANIFEST, List.of());
        var printer = new JsComponent(imports, Map.of(), Map.of());
        var name = UnitName.of("k3f9a");
        var js = new JsWriter();

        printer.descriptor(js, component, name, unit, false);
        printer.function(js, component, name, unit);

        assertEquals("""
                const D_k3f9a = descriptor(1, "");
                const U_k3f9a = (u, p, s) => {
                  const $count = signal(s.count);
                  const e0 = u.el[0];
                  u.listen(e0, "click", () => {
                    startBatch();
                    try {
                      $count($count() + 1);
                    } finally {
                      endBatch();
                    }
                  }, true);
                  u.effect(() => text(e0, "n=" + $count()));
                };
                """, js.finish());

        var header = new JsWriter();
        imports.print(header);
        assertEquals("""
                import {
                  descriptor,
                  endBatch,
                  signal,
                  startBatch,
                  text
                } from "./runtime.4f2a9c1e.js";
                """, header.finish());
    }

    @Test
    void widget_isMountedAfterTheBindingsOfItsElement_withTheReferenceOfTheComponent() {
        var points = variable("points", VariableKind.REACTIVE_PROP);
        var select = new HandlerExpression(null, List.of(variable("index", VariableKind.LOCAL)),
                new CallbackCall(variable("onSelect", VariableKind.PROP), List.of(variable("index", VariableKind.LOCAL)), AT), AT);
        var chart = new BoundElement("div", TagKind.NORMAL, new Address(0),
                List.of(), List.of(click(new WidgetCall(new NonNull(new WidgetRead("chart", AT)), "reset", List.of(), AT))),
                List.of(new StyleVariable("--height", variable("height", VariableKind.REACTIVE_PROP))),
                mount("chart", points, select), List.of(), null);
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of(LINE)), Map.of(), Map.of());
        var js = new JsWriter();

        printer.function(js, withWidget("app.Chart", "chart"), UnitName.of("k3f9a"), unit("app.Chart", chart));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const widget$chart = u.widget();
                  const e0 = u.el[0];
                  u.listen(e0, "click", () => {
                    startBatch();
                    try {
                      nonNull(widget$chart.get()).reset();
                    } finally {
                      endBatch();
                    }
                  }, true);
                  u.effect(() => styleValue(e0, "--height", p.height()));
                  u.mount(e0, _x0, () => [p.points(), (index$) => {
                    startBatch();
                    try {
                      p.onSelect(index$);
                    } finally {
                      endBatch();
                    }
                  }], widget$chart);
                };
                """, js.finish());
    }

    @Test
    void widgetOfABranch_usesTheReferenceOfTheComponent() {
        var chart = new BoundElement("div", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), mount("chart"), List.of(), null);
        var unit = unit("app.Chart", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                show(0, variable("open", VariableKind.REACTIVE_PROP), branch(chart), branch()))));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of(LINE)), Map.of(), Map.of());
        var js = new JsWriter();

        printer.function(js, withWidget("app.Chart", "chart"), UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const widget$chart = u.widget();
                  const U_k3f9a_t0 = (u) => {
                    const e0 = u.el[0];
                    u.mount(e0, _x0, () => [], widget$chart);
                  };
                  u.show(0, () => p.open(), D_k3f9a_t0, U_k3f9a_t0, null, null);
                };
                """, js.finish());
    }

    @Test
    void argumentOfAWidget_thatReadsTheStatusOfAHandler_declaresTheStatus() {
        var pending = new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, AT);
        var chart = new BoundElement("div", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), mount(null, pending), List.of(), null);
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of(LINE)), Map.of(), Map.of());
        var js = new JsWriter();

        printer.function(js, component("app.Chart", List.of()), UnitName.of("k3f9a"), unit("app.Chart", chart));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const queue = u.queue();
                  const status$save = queue.status("save");
                  const e0 = u.el[0];
                  u.mount(e0, _x0, () => [status$save.pending()]);
                };
                """, js.finish());
    }

    @Test
    void serverHandler_waitsInTheQueueOfItsComponent_alsoInABranch() {
        var component = component("app.Notes", List.of(new StateField("open", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), null)));
        var save = new ServerRun("app.Notes", "save", 0, 0, List.of(), List.of(), false, AT);
        var clear = new ServerRun("app.Notes", "save.2", 0, 0, List.of(), List.of(), false, AT);
        var button = new BoundElement("button", TagKind.NORMAL, new Address(0),
                List.of(), List.of(click(save)), List.of(), null, List.of(), null);
        var link = new BoundElement("a", TagKind.NORMAL, new Address(0),
                List.of(), List.of(click(clear)), List.of(), null, List.of(), null);
        var unit = unit("app.Notes", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                button,
                show(0, variable("open", VariableKind.STATE), branch(link), branch()))));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Notes", "k3f9a"), Map.of());
        var js = new JsWriter();

        printer.function(js, component, UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $open = signal(s.open);
                  const queue = u.queue();
                  const e0 = u.el[0];
                  u.listen(e0, "click", queue(null, async () => {
                    let r$0;
                    r$0 = await call(null, "k3f9a", [
                      { action: "save", args: () => ({}) }
                    ]);
                    await run(r$0, 0);
                  }), true);
                  const U_k3f9a_t0 = (u) => {
                    const e0 = u.el[0];
                    u.listen(e0, "click", queue(null, async () => {
                      let r$0;
                      r$0 = await call(null, "k3f9a", [
                        { action: "save.2", args: () => ({}) }
                      ]);
                      await run(r$0, 0);
                    }), true);
                  };
                  u.show(0, () => $open(), D_k3f9a_t0, U_k3f9a_t0, null, null);
                };
                """, js.finish());
    }

    @Test
    void handlerOfAMethod_waitsInTheQueueWithItsStatus_andTheMarkupReadsTheStatus() {
        var component = component("app.Notes", List.of());
        var save = new ServerRun("app.Notes", "save", 0, 0, List.of(), List.of(), false, AT);
        var button = new BoundElement("button", TagKind.NORMAL, new Address(0),
                List.of(attribute("disabled", "disabled", new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, AT), AttributeKind.BOOLEAN)),
                List.of(new EventAttribute("onclick", "click", true, new HandlerExpression("save", List.of(), save, AT), AT)),
                List.of(), null, List.of(), null);
        var unit = unit("app.Notes", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                button,
                new BoundaryText(new BoundaryId(0), new StatusRead(StatusOwner.handler("save"), StatusFacet.ERROR, AT)))));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Notes", "k3f9a"), Map.of());
        var js = new JsWriter();

        printer.function(js, component, UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const queue = u.queue();
                  const status$save = queue.status("save");
                  const e0 = u.el[0];
                  u.listen(e0, "click", queue(status$save, async () => {
                    let r$0;
                    r$0 = await call(status$save, "k3f9a", [
                      { action: "save", args: () => ({}) }
                    ]);
                    await run(r$0, 0);
                  }), true);
                  u.effect(() => property(e0, "disabled", status$save.pending()));
                  u.text(0, () => status$save.error());
                };
                """, js.finish());
    }

    @Test
    void componentThatOnlyReadsAStatus_hasAQueueForTheStatus() {
        var component = component("app.Notes", List.of());
        var unit = unit("app.Notes", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(
                new BoundaryText(new BoundaryId(0), new FailedWith(StatusOwner.handler("save"), "app.LimitException", AT)))));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of());
        var js = new JsWriter();

        printer.function(js, component, UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const queue = u.queue();
                  const status$save = queue.status("save");
                  u.text(0, () => status$save.failedWith("app.LimitException"));
                };
                """, js.finish());
    }

    @Test
    void queries_areMadeAfterTheState_withTheirInputsAndOptions_andTheMarkupReadsThemInEffects() {
        var text = variable("text", VariableKind.STATE);
        var enabled = new UnaryExpression(UnaryOperator.NOT, new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, AT), AT);
        var component = component("app.Search", List.of(new StateField("text", TypeRef.declared("java.lang", "String"), null)), List.of(), List.of(
                new QueryField("found", TASKS, "found$q7c2k", List.of("app.Tasks"), List.of(new RunArgument("text", text), new RunArgument("shop", variable("shop", VariableKind.REACTIVE_PROP))), 300, enabled),
                query("total", new RunArgument("found", new QueryData("found", AT))),
                query("all")));
        var unit = unit("app.Search", bound(List.of(attribute("hidden", "hidden", new StatusRead(StatusOwner.query("found"), StatusFacet.PENDING, AT), AttributeKind.BOOLEAN)),
                List.of(), new QueryData("total", AT)));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Search", "k3f9a"), Map.of());
        var js = new JsWriter();

        printer.function(js, component, UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $text = signal(s.text);
                  const queue = u.queue();
                  const status$save = queue.status("save");
                  const query$found = u.query("found", "k3f9a", "found$q7c2k", () => ({ text: $text(), shop: p.shop() }), { list: true, debounce: 300, enabled: () => !status$save.pending() });
                  const query$total = u.query("total", "k3f9a", "total$q7c2k", () => ({ found: query$found.data() }));
                  const query$all = u.query("all", "k3f9a", "all$q7c2k", () => ({}));
                  const e0 = u.el[0];
                  u.effect(() => property(e0, "hidden", query$found.status.pending()));
                  u.effect(() => text(e0, query$total.data()));
                };
                """, js.finish());
    }

    @Test
    void componentWithOnlyAQuery_hasAFunctionThatMakesIt() {
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Search", "k3f9a"), Map.of());
        var js = new JsWriter();

        printer.function(js, component("app.Search", List.of(), List.of(), List.of(query("all"))), UnitName.of("k3f9a"),
                unit("app.Search", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of())));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const query$all = u.query("all", "k3f9a", "all$q7c2k", () => ({}));
                };
                """, js.finish());
    }

    @Test
    void propThatOnlyAQueryOfTheChildReads_getsItsDefault_whenTheParentGivesNone() {
        var shop = new PropField("shop", TypeRef.declared("java.lang", "String"), false, string("main"));
        var unread = new PropField("title", TypeRef.declared("java.lang", "String"), false, string("Search"));
        var child = component("app.Search", List.of(), List.of(shop, unread), List.of(query("all", new RunArgument("shop", variable("shop", VariableKind.REACTIVE_PROP)))));
        var unit = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ComponentPlan("app.Search", new BoundaryId(0), List.of()))));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Search", "a1b2c"), Map.of("app.Search", child));
        var js = new JsWriter();

        printer.function(js, component("app.Home", List.of()), UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  u.component(0, D_a1b2c, U_a1b2c, {
                    shop: () => "main",
                  });
                };
                """, js.finish());
    }

    @Test
    void componentWithoutAServerHandler_hasNoQueue() {
        var component = component("app.Counter", List.of());
        var unit = unit("app.Counter", new BoundElement("button", TagKind.NORMAL, new Address(0),
                List.of(), List.of(click(new CallbackCall(variable("onPress", VariableKind.PROP), List.of(), AT))), List.of(), null, List.of(), null));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of());
        var js = new JsWriter();

        printer.function(js, component, UnitName.of("k3f9a"), unit);

        assertFalse(js.finish().contains("queue"));
    }

    static List<Arguments> bindingArguments = List.of(
            argumentSet("text of a plain prop is one direct call",
                    bound(List.of(), List.of(), variable("title", VariableKind.PROP)),
                    "text(e0, p.title);"),
            argumentSet("text of a reactive prop is an effect",
                    bound(List.of(), List.of(), variable("title", VariableKind.REACTIVE_PROP)),
                    "u.effect(() => text(e0, p.title()));"),
            argumentSet("attribute is a property with its JavaScript name",
                    bound(List.of(attribute("class", "className", variable("kind", VariableKind.STATE), AttributeKind.CLASS)), List.of(), null),
                    "u.effect(() => property(e0, \"className\", $kind()));"),
            argumentSet("boolean attribute is a property",
                    bound(List.of(attribute("disabled", "disabled", variable("busy", VariableKind.STATE), AttributeKind.BOOLEAN)), List.of(), null),
                    "u.effect(() => property(e0, \"disabled\", $busy()));"),
            argumentSet("URL attribute is a URL property",
                    bound(List.of(attribute("href", "href", variable("link", VariableKind.STATE), AttributeKind.URL)), List.of(), null),
                    "u.effect(() => urlProperty(e0, \"href\", $link()));"),
            argumentSet("style is a style value",
                    bound(List.of(), List.of(new StyleVariable("--size", variable("size", VariableKind.PROP))), null),
                    "styleValue(e0, \"--size\", p.size);"),
            argumentSet("constant attribute and style are only in the HTML",
                    bound(List.of(attribute("class", "className", string("big"), AttributeKind.CLASS)),
                            List.of(new StyleVariable("color", string("red"))), variable("title", VariableKind.PROP)),
                    "text(e0, p.title);"),
            argumentSet("attributes, then styles, then the text",
                    bound(List.of(attribute("title", "title", variable("hint", VariableKind.PROP), AttributeKind.VALUE)),
                            List.of(new StyleVariable("--size", variable("size", VariableKind.PROP))), variable("title", VariableKind.PROP)),
                    "property(e0, \"title\", p.hint);\nstyleValue(e0, \"--size\", p.size);\ntext(e0, p.title);")
    );

    @ParameterizedTest
    @FieldSource("bindingArguments")
    void binding_isAnEffect_onlyWhenItIsReactive(BoundElement element, String bindings) {
        var js = new JsWriter();
        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"), unit("app.Home", element));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const e0 = u.el[0];
                """ + bindings.indent(2) + "};\n", js.finish());
    }

    @Test
    void dynamicTexts_areUnitTextCalls_inTheOrderOfTheirIds_afterTheBindingsOfTheElements() {
        var component = component("app.Home", List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), null)));
        var unit = unit("app.Home", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(
                new BoundaryText(new BoundaryId(1), variable("title", VariableKind.PROP)),
                bound(List.of(), List.of(), variable("title", VariableKind.PROP)),
                new BoundaryText(new BoundaryId(0), binary(string("n="), BinaryOperator.ADD, variable("count", VariableKind.STATE))))));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of());
        var name = UnitName.of("k3f9a");
        var js = new JsWriter();

        printer.descriptor(js, component, name, unit, false);
        printer.function(js, component, name, unit);

        assertEquals("""
                const D_k3f9a = descriptor(1, "tt");
                const U_k3f9a = (u, p, s) => {
                  const $count = signal(s.count);
                  const e0 = u.el[0];
                  text(e0, p.title);
                  u.text(0, () => "n=" + $count());
                  u.text(1, () => p.title);
                };
                """, js.finish());
    }

    @Test
    void elements_eventsAndBindings_areInTheOrderOfTheAddresses() {
        var inner = new BoundElement("input", TagKind.VOID, new Address(0),
                List.of(attribute("value", "value", variable("draft", VariableKind.STATE), AttributeKind.VALUE)),
                List.of(new EventAttribute("oninput", "input", true, new HandlerExpression(null, List.of(), new BlockExpression(List.of(), AT), AT), AT)),
                List.of(), null, List.of(), null);
        var outer = new BoundElement("form", TagKind.NORMAL, new Address(1),
                List.of(attribute("title", "title", variable("hint", VariableKind.PROP), AttributeKind.VALUE)),
                List.of(new EventAttribute("onsubmit", "submit", false, new HandlerExpression(null, List.of(), new BlockExpression(List.of(), AT), AT), AT)),
                List.of(), null, List.of(inner), null);
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"), unit("app.Home", outer));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const e0 = u.el[0];
                  const e1 = u.el[1];
                  u.listen(e0, "input", () => {}, true);
                  u.listen(e1, "submit", () => {}, false);
                  u.effect(() => property(e0, "value", $draft()));
                  property(e1, "title", p.hint);
                };
                """, js.finish());
    }

    @Test
    void stateOfTheTypeReactiveList_isAListState() {
        var component = component("app.Home", List.of(
                new StateField("tasks", TypeRef.reactiveList(TypeRef.declared("app", "Task")), null),
                new StateField("draft", TypeRef.declared("java.lang", "String"), null)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component, UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("main", TagKind.NORMAL, List.of(), List.of(), List.of())));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $tasks = u.listState(s.tasks);
                  const $draft = signal(s.draft);
                };
                """, js.finish());
    }

    @Test
    void componentWithoutStateAndElements_hasAnEmptyFunction() {
        var unit = unit("app.Logo", new PlainElement("img", TagKind.VOID, List.of(), List.of(), List.of()));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of());
        var name = UnitName.of("a1b2c");
        var component = component("app.Logo", List.of());
        var js = new JsWriter();

        printer.descriptor(js, component, name, unit, false);
        printer.function(js, component, name, unit);

        assertEquals("""
                const D_a1b2c = descriptor(0, "");
                const U_a1b2c = (u, p, s) => {};
                """, js.finish());
    }

    @Test
    void eventWithACallbackProp_listensWithTheFunctionOfTheParent() {
        var component = component("app.Child", List.of());
        var unit = unit("app.Child", new BoundElement("form", TagKind.NORMAL, new Address(0), List.of(),
                List.of(new EventAttribute("onclick", "click", true, variable("clear", VariableKind.PROP), AT),
                        new EventAttribute("onsubmit", "submit", false, variable("save", VariableKind.PROP), AT)),
                List.of(), null, List.of(), null));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of());
        var js = new JsWriter();

        printer.function(js, component, UnitName.of("a1b2c"), unit);

        assertEquals("""
                const U_a1b2c = (u, p, s) => {
                  const e0 = u.el[0];
                  u.listen(e0, "click", p.clear, true);
                  u.listen(e0, "submit", p.save, false);
                };
                """, js.finish());
        assertEquals(List.of("click"), printer.delegatedEvents());
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("unit of a row", component("app.Home", List.of()),
                    new UnitPlan("app.Home", UnitKind.ITEM, List.of(new PlainElement("li", TagKind.NORMAL, List.of(), List.of(), List.of())))),
            argumentSet("plan of another component", component("app.Home", List.of()),
                    unit("app.Panel", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of()))),
            argumentSet("content of a slot", component("app.Home", List.of()),
                    unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                            new ComponentPlan("app.Panel", new BoundaryId(0), List.of(
                                    new ViewArgument(TypeRef.declared("app", "View"), List.of(new TextContent("body", new BoundaryId(1), string("x")))))))))),
            argumentSet("component outside the closure", component("app.Home", List.of()),
                    unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                            new ComponentPlan("app.Gone", new BoundaryId(0), List.of()))))),
            argumentSet("event without a handler expression", component("app.Home", List.of()),
                    unit("app.Home", new BoundElement("button", TagKind.NORMAL, new Address(0), List.of(),
                            List.of(new EventAttribute("onclick", "click", true, variable("save", VariableKind.STATE), AT)),
                            List.of(), null, List.of(), null)))
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void unitThatTheFunctionCannotPrint_isRejected(ComponentBlueprint component, UnitPlan unit) {
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of());

        assertThrows(IllegalArgumentException.class, () -> printer.function(new JsWriter(), component, UnitName.of("k3f9a"), unit));
    }

    @Test
    void childComponent_getsItsDataAsGetters_itsCallbacksAsFunctions_andItsSeedsAsValues() {
        var count = variable("count", VariableKind.STATE);
        var child = new ComponentPlan("app.Counter", new BoundaryId(0), List.of(
                new ValueArgument(count, List.of(new Target.StateSeed("start"))),
                new ValueArgument(variable("title", VariableKind.REACTIVE_PROP), List.of(new Target.Prop("label"))),
                new ValueArgument(new HandlerExpression(null, List.of(), new UnaryExpression(UnaryOperator.POSTFIX_INCREMENT, count, AT), AT),
                        List.of(new Target.Prop("onPress"))),
                new ValueArgument(variable("onSave", VariableKind.PROP), List.of(new Target.Prop("onSave"))),
                new ViewArgument(TypeRef.declared("app", "View"), List.of())));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Counter", "h77c1"), Map.of())
                .function(js, component("app.Home", List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), null))), UnitName.of("k3f9a"),
                        unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(child))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $count = signal(s.count);
                  u.component(0, D_h77c1, U_h77c1, {
                    label: () => p.title(),
                    onPress: () => {
                      startBatch();
                      try {
                        $count($count() + 1);
                      } finally {
                        endBatch();
                      }
                    },
                    onSave: p.onSave,
                  }, { start: $count() });
                };
                """, js.finish());
    }

    @Test
    void childComponent_getsThePlaceOfABoundField_asTheSignalOfItsOwner() {
        var child = new ComponentPlan("app.TextField", new BoundaryId(0), List.of(
                new ValueArgument(variable("name", VariableKind.STATE), List.of(new Target.Bound("value"))),
                new ValueArgument(variable("note", VariableKind.BOUND), List.of(new Target.Bound("hint"))),
                new ValueArgument(variable("note", VariableKind.BOUND), List.of(new Target.Prop("label")))));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.TextField", "t3x7f"), Map.of())
                .function(js, component("app.Profile", List.of(new StateField("name", TypeRef.declared("java.lang", "String"), null))), UnitName.of("k3f9a"),
                        unit("app.Profile", child));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $name = signal(s.name);
                  u.component(0, D_t3x7f, U_t3x7f, {
                    label: () => p.note(),
                    value: $name,
                    hint: p.note,
                  });
                };
                """, js.finish());
    }

    @Test
    void childComponent_getsThePlaceOfAComponentOfTheRowItem_asASignalOfTheRuntime() {
        var child = new ComponentPlan("app.TextField", new BoundaryId(0), List.of(
                new ValueArgument(new ItemPlace(variable("task", VariableKind.PROP), List.of("title"), Position.NONE),
                        List.of(new Target.Bound("value")))));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.TextField", "t3x7f"), Map.of())
                .function(js, component("app.TaskRow", List.of()), UnitName.of("k3f9a"), unit("app.TaskRow", child));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  u.component(0, D_t3x7f, U_t3x7f, {
                    value: itemPlace(p.task, "title"),
                  });
                };
                """, js.finish());
    }

    @Test
    void rowThatGetsAPlace_isRejected() {
        var row = new RowComponent("app.Row", List.of(
                new ValueArgument(variable("name", VariableKind.STATE), List.of(new Target.Bound("value")))));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Row", "r0w12"), Map.of());

        assertThrows(IllegalArgumentException.class, () -> printer.function(new JsWriter(), component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list)))));
    }

    static List<Arguments> childArguments = List.of(
            argumentSet("without props and seeds", List.of(), "u.component(0, D_h77c1, U_h77c1);"),
            argumentSet("with seeds only", List.of(new ValueArgument(integer(1), List.of(new Target.StateSeed("start")))),
                    "u.component(0, D_h77c1, U_h77c1, {}, { start: 1 });"),
            argumentSet("with an argument without a target", List.of(new ValueArgument(integer(1), List.of())),
                    "u.component(0, D_h77c1, U_h77c1);"),
            argumentSet("with one argument for a prop and a seed", List.of(new ValueArgument(integer(1), List.of(new Target.StateSeed("count"), new Target.Prop("start")))),
                    "u.component(0, D_h77c1, U_h77c1, {\n  start: () => 1,\n}, { count: 1 });")
    );

    @ParameterizedTest
    @FieldSource("childArguments")
    void childComponent_leavesOutWhatItDoesNotGet(List<ArgumentPlan> arguments, String call) {
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Counter", "h77c1"), Map.of())
                .function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                        unit("app.Home", new ComponentPlan("app.Counter", new BoundaryId(0), arguments)));

        assertEquals("const U_k3f9a = (u, p, s) => {\n" + call.indent(2) + "};\n", js.finish());
    }

    @Test
    void childBoundaries_areInTheOrderOfTheirIds() {
        var js = new JsWriter();
        var unit = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ComponentPlan("app.Counter", new BoundaryId(1), List.of()),
                new BoundaryText(new BoundaryId(0), variable("title", VariableKind.STATE)),
                new ComponentPlan("app.Counter", new BoundaryId(2), List.of()))));

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Counter", "h77c1"), Map.of())
                .function(js, component("app.Home", List.of()), UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  u.text(0, () => $title());
                  u.component(1, D_h77c1, U_h77c1);
                  u.component(2, D_h77c1, U_h77c1);
                };
                """, js.finish());
    }

    @Test
    void condition_printsItsBranchesAsClosures_beforeTheCallOfShow() {
        var open = variable("open", VariableKind.STATE);
        var whenTrue = branch(new BoundElement("p", TagKind.NORMAL, new Address(0), List.of(), List.of(click(new AssignmentExpression(open, new LiteralExpression(false, LiteralKind.BOOLEAN, AT), AT))),
                List.of(), null, List.of(), variable("title", VariableKind.REACTIVE_PROP)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of(new StateField("open", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), null))), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(show(0, open, whenTrue, branch())))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $open = signal(s.open);
                  const U_k3f9a_t0 = (u) => {
                    const e0 = u.el[0];
                    u.listen(e0, "click", () => {
                      startBatch();
                      try {
                        $open(false);
                      } finally {
                        endBatch();
                      }
                    }, true);
                    u.effect(() => text(e0, p.title()));
                  };
                  u.show(0, () => $open(), D_k3f9a_t0, U_k3f9a_t0, null, null);
                };
                """, js.finish());
    }

    @Test
    void conditionInABranch_isAClosureInTheClosureOfTheBranch() {
        var plain = new PlainElement("hr", TagKind.VOID, List.of(), List.of(), List.of());
        var elseIf = show(0, variable("other", VariableKind.PROP), branch(plain), branch());
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(show(0, variable("first", VariableKind.PROP), branch(plain), branch(elseIf))))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_t0 = (u) => {};
                  const U_k3f9a_f0 = (u) => {
                    const U_k3f9a_f0_t0 = (u) => {};
                    u.show(0, () => p.other, D_k3f9a_f0_t0, U_k3f9a_f0_t0, null, null);
                  };
                  u.show(0, () => p.first, D_k3f9a_t0, U_k3f9a_t0, D_k3f9a_f0, U_k3f9a_f0);
                };
                """, js.finish());
    }

    @Test
    void list_isARowClosureBeforeTheCallOfList_andTheRowPatchesWhatReadsOnlyItsItem() {
        var task = variable("task", VariableKind.LOOP_ITEM);
        var value = new RefRead(task, RefFacet.VALUE, AT);
        var li = new BoundElement("li", TagKind.NORMAL, new Address(0),
                List.of(attribute("title", "title", new MemberExpression("note", value, AT), AttributeKind.VALUE),
                        attribute("class", "className", variable("theme", VariableKind.STATE), AttributeKind.CLASS)),
                List.of(), List.of(), null, List.of(), new MemberExpression("title", value, AT));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of("value"),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(li)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of(new StateField("theme", TypeRef.declared("java.lang", "String"), null))),
                UnitName.of("k3f9a"), unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $theme = signal(s.theme);
                  const U_k3f9a_i0 = (u, task$) => {
                    const e0 = u.el[0];
                    u.effect(() => property(e0, "className", $theme()));
                    u.effect(() => {
                      property(e0, "title", task$.value().note);
                      text(e0, task$.value().title);
                    });
                  };
                  u.list(0, D_k3f9a_i0, U_k3f9a_i0, () => $tasks(), (task$) => task$.id);
                };
                """, js.finish());
    }

    @Test
    void listThatTracksThePosition_tellsTheRuntime_andARowWithOnePatchHasAShortEffect() {
        var task = variable("task", VariableKind.LOOP_ITEM);
        var li = new BoundElement("li", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(),
                new RefRead(task, RefFacet.INDEX, AT));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.PROP), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of("position"),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(li)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_i0 = (u, task$) => {
                    const e0 = u.el[0];
                    u.effect(() => text(e0, task$.index()));
                  };
                  u.list(0, D_k3f9a_i0, U_k3f9a_i0, () => p.tasks, (task$) => task$.id, undefined, true);
                };
                """, js.finish());
    }

    @Test
    void listKeyedByItsItem_givesTheItemAsTheKey() {
        var list = new ListPlan(new BoundaryId(0), variable("names", VariableKind.STATE), "name", TypeRef.declared("java.lang", "String"), ListKey.ITEM, Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(new PlainElement("li", TagKind.NORMAL, List.of(), List.of(), List.of()))));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_i0 = (u, name$) => {};
                  u.list(0, D_k3f9a_i0, U_k3f9a_i0, () => $names(), (name$) => name$);
                };
                """, js.finish());
    }

    @Test
    void rowThatIsAComponent_isTheFunctionOfTheComponent_withTheItemAsItsProp_andThePosition() {
        var row = new RowComponent("app.Row", List.of(
                new ValueArgument(variable("task", VariableKind.LOOP_ITEM), List.of(new Target.Prop("task")))));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Row", "r0w12"), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_i0 = (u, task$, s) => U_r0w12(u, {
                    task: () => task$,
                  }, s);
                  u.list(0, D_r0w12, U_k3f9a_i0, () => $tasks(), (task$) => task$.id, undefined, true);
                };
                """, js.finish());
    }

    @Test
    void seedOfARowThatIsAComponent_isAFunctionOfTheItem() {
        var task = variable("task", VariableKind.LOOP_ITEM);
        var row = new RowComponent("app.Row", List.of(
                new ValueArgument(task, List.of(new Target.Prop("task"))),
                new ValueArgument(variable("count", VariableKind.STATE), List.of(new Target.StateSeed("clicks"), new Target.StateSeed("start")))));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app", "Task"), new ListKey.Item(), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Row", "r0w12"), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_i0 = (u, task$, s) => U_r0w12(u, {
                    task: () => task$,
                  }, s);
                  u.list(0, D_r0w12, U_k3f9a_i0, () => $tasks(), (task$) => task$, (task$) => ({ clicks: $count(), start: $count() }), true);
                };
                """, js.finish());
    }

    @Test
    void contentOfARowThatIsAComponent_comesFromTheRow_andAFragmentIsAClosureInTheRow() {
        var task = variable("task", VariableKind.LOOP_ITEM);
        var body = new FragmentContent("body", new BoundaryId(2), new UnitPlan("app.Home", UnitKind.SLOT, List.of(
                new BoundElement("b", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(), new MemberExpression("title", task, AT)))));
        var row = new RowComponent("app.Row", List.of(
                new ValueArgument(task, List.of(new Target.Prop("task"))),
                new ViewArgument(TypeRef.declared("app", "View"), List.of(new TextContent("header", new BoundaryId(1), string("x")))),
                new ViewArgument(TypeRef.declared("app", "View"), List.of(body))));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Row", "r0w12"), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_i0 = (u, task$, s) => {
                    const U_k3f9a_i0_s2 = (u) => {
                      const e0 = u.el[0];
                      text(e0, task$.title);
                    };
                    U_r0w12(u, {
                      task: () => task$,
                      header: u.row.textContent(1, () => "x"),
                      body: u.row.content(2, D_k3f9a_i0_s2, U_k3f9a_i0_s2),
                    }, s);
                  };
                  u.list(0, D_r0w12, U_k3f9a_i0, () => $tasks(), (task$) => task$.id, undefined, true);
                };
                """, js.finish());
    }

    @Test
    void rowWithoutBindings_hasAnEmptyClosure() {
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list(0)))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_i0 = (u, task$) => {};
                  u.list(0, D_k3f9a_i0, U_k3f9a_i0, () => $tasks(), (task$) => task$.id);
                };
                """, js.finish());
    }

    @Test
    void contentOfASlot_isAPropOfTheWrapper_andAFragmentIsAClosureBeforeTheCall() {
        var count = variable("count", VariableKind.STATE);
        var header = new TextContent("header", new BoundaryId(1), binary(string("n="), BinaryOperator.ADD, count));
        var body = new FragmentContent("body", new BoundaryId(2), new UnitPlan("app.Home", UnitKind.SLOT, List.of(
                new BoundElement("b", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(), count))));
        var panel = new ComponentPlan("app.Panel", new BoundaryId(0), List.of(
                new ValueArgument(string("Hi"), List.of(new Target.Prop("title"))),
                new ViewArgument(TypeRef.declared("app", "View"), List.of(header)),
                new ViewArgument(TypeRef.declared("app", "View"), List.of(body))));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of("app.Panel", "h77c1"), Map.of())
                .function(js, component("app.Home", List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), null))), UnitName.of("k3f9a"), unit("app.Home", panel));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $count = signal(s.count);
                  const U_k3f9a_s2 = (u) => {
                    const e0 = u.el[0];
                    u.effect(() => text(e0, $count()));
                  };
                  u.component(0, D_h77c1, U_h77c1, {
                    title: () => "Hi",
                    header: u.textContent(1, () => "n=" + $count()),
                    body: u.content(2, D_k3f9a_s2, U_k3f9a_s2),
                  });
                };
                """, js.finish());
    }

    @Test
    void slot_showsTheContentOfItsProp_alsoInABranch() {
        var whenTrue = branch(new SlotPlan("body", 0));
        var unit = unit("app.Panel", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new SlotPlan("header", 0), show(0, variable("open", VariableKind.STATE), whenTrue, branch()))));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of())
                .function(js, component("app.Panel", List.of(new StateField("open", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), null))), UnitName.of("h77c1"), unit);

        assertEquals("""
                const U_h77c1 = (u, p, s) => {
                  const $open = signal(s.open);
                  const U_h77c1_t0 = (u) => {
                    u.slot(0, p.body);
                  };
                  u.show(0, () => $open(), D_h77c1_t0, U_h77c1_t0, null, null);
                  u.slot(0, p.header);
                };
                """, js.finish());
    }

    @Test
    void descriptorOfAUnitThatTheBrowserCreates_hasItsTemplate() {
        var imports = new Imports(RuntimeFixture.MANIFEST, List.of());
        var printer = new JsComponent(imports, Map.of(), Map.of());
        var js = new JsWriter();

        printer.descriptor(js, component("app.Home", List.of()), UnitName.of("k3f9a_t0"), branch(bound(List.of(), List.of(), variable("title", VariableKind.PROP))), true);
        printer.descriptor(js, component("app.Home", List.of()), UnitName.of("k3f9a_f0"), branch(show(0, variable("other", VariableKind.PROP), branch(new PlainElement("hr", TagKind.VOID, List.of(), List.of(), List.of())), branch())), true);

        assertEquals("""
                const T_k3f9a_t0 = template("<span o:id=\\"0\\"></span>");
                const D_k3f9a_t0 = descriptor(1, "", T_k3f9a_t0);
                const T_k3f9a_f0 = fragment("<!--$ id=0--><!--/-->");
                const D_k3f9a_f0 = descriptor(0, "s", T_k3f9a_f0);
                """, js.finish());
    }

    @Test
    void descriptorOfAComponentThatTheBrowserCreates_hasItsInit_withTheInitializers_andTheDefaultValues() {
        var component = component("app.Counter", List.of(
                new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), integer(3)),
                new StateField("label", TypeRef.declared("java.lang", "String"), string("Add")),
                new StateField("open", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), null),
                new StateField("step", new TypeRef.Primitive(PrimitiveKind.DOUBLE), null),
                new StateField("item", TypeRef.declared("app", "Task"), null)));
        var unit = unit("app.Counter", bound(List.of(), List.of(), variable("label", VariableKind.STATE)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).descriptor(js, component, UnitName.of("h77c1"), unit, true);

        assertEquals("""
                const T_h77c1 = template("<span o:id=\\"0\\"></span>");
                const D_h77c1 = descriptor(1, "", T_h77c1, (z) => ({ count: 3, label: "Add", open: false, step: 0, item: null, ...z }));
                """, js.finish());
    }

    @Test
    void initOfAComponentWithSharedConstants_readsThemFromTheUnit() {
        var limits = new SharedConstant("app.Forms", "LIMITS", AT);
        var component = new ComponentBlueprint("app.Counter", "Counter", "Counter.java", true, null, null,
                List.of(new StateField("limits", TypeRef.declared("app", "Limits"), limits)), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(limits), List.of(), List.of(), null);
        var unit = unit("app.Counter", bound(List.of(), List.of(), string("Add")));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).descriptor(js, component, UnitName.of("h77c1"), unit, true);

        var printed = js.finish();
        assertTrue(printed.contains("(z, u) => ({ limits: u.constant(\"app.Forms#LIMITS\"), ...z })"), printed);
    }

    @Test
    void descriptorOfAComponentWithoutState_orFromTheServer_hasNoInit() {
        var unit = unit("app.Counter", bound(List.of(), List.of(), variable("title", VariableKind.PROP)));
        var printer = new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of());
        var js = new JsWriter();

        printer.descriptor(js, component("app.Counter", List.of()), UnitName.of("h77c1"), unit, true);
        printer.descriptor(js, component("app.Counter", List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), integer(3)))), UnitName.of("k3f9a"), unit, false);

        assertEquals("""
                const T_h77c1 = template("<span o:id=\\"0\\"></span>");
                const D_h77c1 = descriptor(1, "", T_h77c1);
                const D_k3f9a = descriptor(1, "");
                """, js.finish());
    }

    @Test
    void localsOfRender_areComputedValues_beforeTheElements_andAReadIsACall() {
        var tasks = variable("tasks", VariableKind.STATE);
        var t = variable("t", VariableKind.LOCAL);
        var open = new ListQuery(tasks, List.of(
                new ListStage.Where(t, new UnaryExpression(UnaryOperator.NOT, new MemberExpression("done", t, AT), AT)),
                new ListStage.SortedBy("title")), AT);
        var count = new ListSize(variable("open", VariableKind.DERIVED), AT);
        var task = variable("task", VariableKind.LOOP_ITEM);
        var row = new ElementNode("li", TagKind.NORMAL, List.of(), List.of(), List.of(), null,
                List.of(new TextNode(new MemberExpression("title", new RefRead(task, RefFacet.VALUE, AT), AT), AT)), AT);
        var view = new LetExpression(List.of(local("open", TASKS, open), local("count", new TypeRef.Primitive(PrimitiveKind.INT), count)),
                new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(
                        new TextNode(binary(variable("count", VariableKind.DERIVED), BinaryOperator.ADD, string(" open")), AT),
                        new EachNode(variable("open", VariableKind.DERIVED), task, TypeRef.declared("app", "Task"), row, new ListKey.Field("id"), AT)), AT), AT);
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of(new StateField("tasks", TASKS, null))),
                UnitName.of("k3f9a"), PlanBuilder.componentPlan("app.Home", view));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $tasks = u.listState(s.tasks);
                  const open$ = u.computed(() => query($tasks(), [where((t$) => !t$.done), sortedBy("title")]));
                  const count$ = u.computed(() => open$().length);
                  u.text(0, () => count$() + " open");
                  const U_k3f9a_i1 = (u, task$) => {
                    const e0 = u.el[0];
                    u.effect(() => text(e0, task$.value().title));
                  };
                  u.list(1, D_k3f9a_i1, U_k3f9a_i1, () => open$(), (task$) => task$.id);
                };
                """, js.finish());
    }

    @Test
    void localOfARow_isInTheClosureOfTheRow_andABindingThatReadsOnlyTheItemThroughItIsAPatch() {
        var task = variable("task", VariableKind.LOOP_ITEM);
        var done = new MemberExpression("done", new RefRead(task, RefFacet.VALUE, AT), AT);
        var li = new BoundElement("li", TagKind.NORMAL, new Address(0),
                List.of(attribute("class", "className", variable("done", VariableKind.DERIVED), AttributeKind.CLASS)),
                List.of(), List.of(), null, List.of(), null);
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of("value"),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(new LocalPlan("done", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), done)), List.of(li)));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"),
                unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const U_k3f9a_i0 = (u, task$) => {
                    const done$ = u.computed(() => task$.value().done);
                    const e0 = u.el[0];
                    u.effect(() => property(e0, "className", done$()));
                  };
                  u.list(0, D_k3f9a_i0, U_k3f9a_i0, () => $tasks(), (task$) => task$.id);
                };
                """, js.finish());
    }

    @Test
    void localList_keepsTheNullOfAProp_andALocalThatReadsNoReactiveValueIsADirectBinding() {
        var span = new BoundElement("span", TagKind.NORMAL, new Address(0),
                List.of(attribute("title", "title", variable("label", VariableKind.DERIVED), AttributeKind.VALUE)),
                List.of(), List.of(), null, List.of(), new ListSize(new NonNull(variable("items", VariableKind.DERIVED)), AT));
        var unit = new UnitPlan("app.Home", UnitKind.COMPONENT,
                List.of(new LocalPlan("items", TASKS, variable("tasks", VariableKind.REACTIVE_PROP)),
                        new LocalPlan("label", TypeRef.declared("java.lang", "String"), variable("title", VariableKind.PROP))),
                List.of(span));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const items$ = u.computed(() => p.tasks());
                  const label$ = u.computed(() => p.title);
                  const e0 = u.el[0];
                  property(e0, "title", label$());
                  u.effect(() => text(e0, nonNull(items$()).length));
                };
                """, js.finish());
    }

    @Test
    void syntheticLocal_keepsItsName() {
        var span = new BoundElement("span", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(),
                new ListSize(variable("q$0", VariableKind.DERIVED), AT));
        var unit = new UnitPlan("app.Home", UnitKind.COMPONENT,
                List.of(new LocalPlan("q$0", TASKS, variable("tasks", VariableKind.STATE))), List.of(span));
        var js = new JsWriter();

        new JsComponent(new Imports(RuntimeFixture.MANIFEST, List.of()), Map.of(), Map.of()).function(js, component("app.Home", List.of()), UnitName.of("k3f9a"), unit);

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const q$0 = u.computed(() => $tasks());
                  const e0 = u.el[0];
                  u.effect(() => text(e0, q$0().length));
                };
                """, js.finish());
    }

    private static WidgetMount mount(String widget, Expression... arguments) {
        return new WidgetMount(LINE, List.of(arguments), widget, AT);
    }

    private static ComponentBlueprint withWidget(String name, String widget) {
        var simpleName = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentBlueprint(name, simpleName, simpleName + ".java", false, null, null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(LINE), List.of(widget),
                new ElementNode("p", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(), AT));
    }

    private static LocalBinding local(String name, TypeRef type, Expression value) {
        return new LocalBinding(name, type, type, value, AT);
    }

    private static UnitPlan branch(PlanNode... roots) {
        return new UnitPlan("app.Home", UnitKind.BRANCH, List.of(roots));
    }

    private static ShowPlan show(int id, Expression condition, UnitPlan whenTrue, UnitPlan whenFalse) {
        return new ShowPlan(new BoundaryId(id), condition, whenTrue, whenFalse);
    }

    private static ListPlan list(int id) {
        return new ListPlan(new BoundaryId(id), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(new PlainElement("li", TagKind.NORMAL, List.of(), List.of(), List.of()))));
    }

    private static QueryField query(String name, RunArgument... arguments) {
        return new QueryField(name, TypeRef.declared("java.lang", "String"), name + "$q7c2k", List.of("app.Tasks"), List.of(arguments), 0, null);
    }

    private static ComponentBlueprint component(String name, List<StateField> state) {
        return component(name, state, List.of(), List.of());
    }

    private static ComponentBlueprint component(String name, List<StateField> state, List<PropField> props, List<QueryField> queries) {
        var simpleName = name.substring(name.lastIndexOf('.') + 1);
        return new ComponentBlueprint(name, simpleName, simpleName + ".java", !state.isEmpty(), null, null, state, props, List.of(), List.of(), queries, List.of(), List.of(), List.of(), List.of(), new ElementNode("p", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(), AT));
    }

    private static UnitPlan unit(String owner, PlanNode root) {
        return new UnitPlan(owner, UnitKind.COMPONENT, List.of(root));
    }

    private static BoundElement bound(List<Attribute> attributes, List<StyleVariable> styles, Expression text) {
        return new BoundElement("span", TagKind.NORMAL, new Address(0), attributes, List.of(), styles, null, List.of(), text);
    }

    private static EventAttribute click(Expression statement) {
        return new EventAttribute("onclick", "click", true, new HandlerExpression(null, List.of(), statement, AT), AT);
    }

    private static Attribute attribute(String htmlName, String jsName, Expression value, AttributeKind kind) {
        return new Attribute(htmlName, jsName, value, kind, AT);
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, AT);
    }

    private static LiteralExpression integer(int value) {
        return new LiteralExpression(value, LiteralKind.INT, AT);
    }

    private static BinaryExpression binary(Expression left, BinaryOperator operator, Expression right) {
        return new BinaryExpression(left, operator, right, AT);
    }
}
