package ua.danyazero.obsession.generator.java;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JavaRendererTest {

    private static final Position AT = Position.NONE;

    private static final VariableExpression TASK = new VariableExpression("task", VariableKind.LOOP_ITEM, AT);

    @Test
    void counter_writesItsBoundary_itsState_andItsMarkup() {
        var component = component("app.Counter", null, List.of(state("count")), List.of());
        var plan = unit("app.Counter", new BoundElement("button", TagKind.NORMAL, new Address(0),
                List.of(attribute("class", string("big"), AttributeKind.CLASS)),
                List.of(), List.of(), List.of(),
                binary(string("n="), BinaryOperator.ADD, variable("count", VariableKind.STATE))));

        assertEquals("""
                package app;

                import java.io.IOException;
                import ua.danyazero.obsession.runtime.Boundary;
                import ua.danyazero.obsession.runtime.Html;
                import ua.danyazero.obsession.runtime.RenderContext;

                public final class Counter$$Renderer {

                    private static final byte[] C0 = Html.bytes("<button class=\\"big\\" o:id=\\"0\\">");
                    private static final byte[] C1 = Html.bytes("</button>");

                    private Counter$$Renderer() { }

                    public static void render(Counter self, RenderContext ctx, Boundary at) throws IOException {
                        ctx.open(at, "k3f9a", s -> {
                            s.state("count", self.count);
                        });
                        ctx.write(C0);
                        ctx.text("n=" + self.count);
                        ctx.write(C1);
                        ctx.close();
                    }
                }
                """, JavaRenderer.print("k3f9a", component, plan));
    }

    @Test
    void componentWithoutState_writesAnEmptyStateWriter() {
        var component = component("app.Logo", null, List.of(), List.of(new PropField("title", "java.lang.String", false)));
        var plan = unit("app.Logo", new PlainElement("img", TagKind.VOID, List.of(attribute("alt", string("Logo"), AttributeKind.VALUE)), List.of(), List.of()));

        assertEquals("""
                    public static void render(Logo self, RenderContext ctx, Boundary at) throws IOException {
                        ctx.open(at, "a1b2c", s -> { });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("a1b2c", component, plan)));
    }

    @Test
    void condition_isAnIfBetweenThePair_andABranchCountsItsBoundariesFromZero() {
        var component = component("app.Home", null, List.of(state("open")), List.of());
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ShowPlan(new BoundaryId(1), variable("open", VariableKind.STATE),
                        branch(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new StaticText(string("yes"))))),
                        branch(new ComponentPlan("app.Badge", new BoundaryId(0), List.of()))))));

        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws IOException {
                        ctx.open(at, "k3f9a", s -> {
                            s.state("open", self.open);
                        });
                        ctx.write(C0);
                        if (self.open) {
                            ctx.write(C1);
                        } else {
                            Badge$$Renderer.render(new Badge(), ctx, Boundary.id(0));
                        }
                        ctx.write(C2);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("k3f9a", component, plan)));
    }

    @Test
    void conditionWithAnEmptyFalseBranch_hasNoElse() {
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ShowPlan(new BoundaryId(0), variable("open", VariableKind.STATE),
                        branch(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of())),
                        new UnitPlan("app.Home", UnitKind.BRANCH, List.of())))));

        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("""
                        if (self.open) {
                            ctx.write(C1);
                        }
                        ctx.write(C2);
                """), printed);
        assertTrue(printed.contains("C0 = Html.bytes(\"<div><!--$ id=0-->\");"), printed);
        assertTrue(printed.contains("C2 = Html.bytes(\"<!--/--></div>\");"), printed);
    }

    @Test
    void page_writesItsProps_butNotItsCallbacks() {
        var component = component("app.Home", new PageConfig("/", "Home", "en", null), List.of(state("count")), List.of(
                new PropField("user", "java.lang.String", false),
                new PropField("onSave", "java.lang.Runnable", true)));
        var plan = unit("app.Home", new PlainElement("main", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws IOException {
                        ctx.open(at, "k3f9a", s -> {
                            s.state("count", self.count);
                            s.prop("user", self.user);
                        });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("k3f9a", component, plan)));
    }

    static List<Arguments> bindingArguments = List.of(
            argumentSet("value attribute", attribute("title", variable("title", VariableKind.STATE), AttributeKind.VALUE), "ctx.attribute(\"title\", self.title);"),
            argumentSet("class attribute", attribute("class", variable("kind", VariableKind.STATE), AttributeKind.CLASS), "ctx.classAttribute(\"class\", self.kind);"),
            argumentSet("boolean attribute", attribute("disabled", variable("busy", VariableKind.STATE), AttributeKind.BOOLEAN), "ctx.booleanAttribute(\"disabled\", self.busy);"),
            argumentSet("URL attribute", attribute("href", variable("link", VariableKind.STATE), AttributeKind.URL), "ctx.urlAttribute(\"href\", self.link);")
    );

    @ParameterizedTest
    @FieldSource("bindingArguments")
    void dynamicAttribute_isACallOfTheContext(Attribute attribute, String call) {
        var plan = unit("app.Home", new BoundElement("input", TagKind.VOID, new Address(0), List.of(attribute), List.of(), List.of(), List.of(), null));

        assertEquals("""
                        ctx.write(C0);
                        %s
                        ctx.write(C1);
                """.formatted(call), calls(JavaRenderer.print("k3f9a", home(), plan)));
    }

    @Test
    void styles_writeTheConstantDeclarationsFirst_thenTheDynamicOnes() {
        var plan = unit("app.Home", new BoundElement("div", TagKind.NORMAL, new Address(0), List.of(), List.of(),
                List.of(new StyleVariable("--width", variable("width", VariableKind.STATE)), new StyleVariable("--color", string("red"))),
                List.of(), null));
        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("C0 = Html.bytes(\"<div o:id=\\\"0\\\" style=\\\"--color:red;\");"), printed);
        assertTrue(printed.contains("C1 = Html.bytes(\"\\\"></div>\");"), printed);
        assertEquals("""
                        ctx.write(C0);
                        ctx.style("--width", self.width);
                        ctx.write(C1);
                """, calls(printed));
    }

    @Test
    void enumConstant_inAValue_importsItsType() {
        var plan = unit("app.Home", new BoundElement("p", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), List.of(),
                new EnumConstantExpression("app.model.Status", "DONE", AT)));

        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("import app.model.Status;\n"), printed);
        assertTrue(printed.contains("ctx.text(Status.DONE);"), printed);
    }

    @Test
    void unitThatIsNotAComponent_isRejected() {
        var plan = new UnitPlan("app.Home", UnitKind.SLOT, List.of(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of())));

        assertThrows(IllegalArgumentException.class, () -> JavaRenderer.print("k3f9a", home(), plan));
    }

    @Test
    void planOfAnotherComponent_isRejected() {
        var plan = unit("app.Other", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertThrows(IllegalArgumentException.class, () -> JavaRenderer.print("k3f9a", home(), plan));
    }

    @Test
    void childComponent_isRenderedByItsRenderer_withANewInstance_atItsBoundary() {
        var child = new ComponentPlan("app.ui.Counter", new BoundaryId(0), List.of(
                new ValueArgument("int", variable("count", VariableKind.STATE), List.of(new Target.StateSeed("start"))),
                new ValueArgument("java.lang.String", string("Add"), List.of(new Target.Prop("label")))));
        var plan = unit("app.Home", new PlainElement("main", TagKind.NORMAL, List.of(), List.of(), List.of(child)));

        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("import app.ui.Counter;\n"), printed);
        assertTrue(printed.contains("import app.ui.Counter$$Renderer;\n"), printed);
        assertEquals("""
                        ctx.write(C0);
                        Counter$$Renderer.render(new Counter(self.count, "Add"), ctx, Boundary.id(0));
                        ctx.write(C1);
                """, body(printed));
    }

    @Test
    void contentOfASlot_isALambdaBeforeTheChild_thatWritesTheBoundaryOfTheCaller() {
        var header = new TextContent("header", new BoundaryId(1), variable("count", VariableKind.STATE));
        var body = new FragmentContent("body", new BoundaryId(2), new UnitPlan("app.Home", UnitKind.SLOT, List.of(
                new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new StaticText(string("hi")))))));
        var panel = new ComponentPlan("app.Panel", new BoundaryId(0), List.of(
                new ViewArgument("ua.danyazero.obsession.api.view.ReactiveChild", List.of(header)),
                new ViewArgument("ua.danyazero.obsession.api.view.ReactiveChild", List.of(body))));
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(panel)));

        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("import ua.danyazero.obsession.runtime.Content;\n"), printed);
        assertTrue(printed.contains("C1 = Html.bytes(\"<p>hi</p>\");"), printed);
        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws IOException {
                        ctx.open(at, "k3f9a", s -> { });
                        ctx.write(C0);
                        Content content0 = () -> {
                            ctx.openContent("k3f9a", 1);
                            ctx.text(self.count);
                            ctx.close();
                        };
                        Content content1 = () -> {
                            ctx.openContent("k3f9a", 2);
                            ctx.write(C1);
                            ctx.close();
                        };
                        Panel$$Renderer.render(new Panel((ReactiveChild) content0, (ReactiveChild) content1), ctx, Boundary.id(0));
                        ctx.write(C2);
                        ctx.close();
                    }
                """, method(printed));
    }

    @Test
    void contentInsideAContent_getsANameOfItsOwn() {
        var inner = new TextContent("body", new BoundaryId(1), variable("count", VariableKind.STATE));
        var card = new ComponentPlan("app.Card", new BoundaryId(0), List.of(new ViewArgument("app.View", List.of(inner))));
        var outer = new FragmentContent("body", new BoundaryId(1), new UnitPlan("app.Home", UnitKind.SLOT, List.of(card)));
        var plan = unit("app.Home", new ComponentPlan("app.Panel", new BoundaryId(0), List.of(new ViewArgument("app.View", List.of(outer)))));

        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("""
                        Content content0 = () -> {
                            ctx.openContent("k3f9a", 1);
                            Content content1 = () -> {
                                ctx.openContent("k3f9a", 1);
                                ctx.text(self.count);
                                ctx.close();
                            };
                            Card$$Renderer.render(new Card((View) content1), ctx, Boundary.id(0));
                            ctx.close();
                        };
                        Panel$$Renderer.render(new Panel((View) content0), ctx, Boundary.id(0));
                """), printed);
    }

    @Test
    void slot_writesTheContentThatTheCallerGave() {
        var panel = component("app.Panel", null, List.of(), List.of());
        var plan = unit("app.Panel", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(new SlotPlan("body", 0))));

        assertEquals("""
                        ctx.write(C0);
                        ((Content) self.body).write();
                        ctx.write(C1);
                """, body(JavaRenderer.print("h77c1", panel, plan)));
    }

    @Test
    void list_isALoopBetweenThePair_andEachRowOpensTheBoundaryOfItsKey() {
        var row = li(new MemberExpression("title", read(TASK, RefFacet.VALUE), AT));
        var plan = unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(
                list(0, variable("tasks", VariableKind.STATE), Set.of(), row))));

        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("import app.model.Task;\n"), printed);
        assertTrue(printed.contains("C0 = Html.bytes(\"<ul><!--$ id=0-->\");"), printed);
        assertTrue(printed.contains("C1 = Html.bytes(\"<li o:id=\\\"0\\\">\");"), printed);
        assertTrue(printed.contains("C3 = Html.bytes(\"<!--/--></ul>\");"), printed);
        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws IOException {
                        ctx.open(at, "k3f9a", s -> { });
                        ctx.write(C0);
                        var keys$0 = ctx.keys();
                        for (Task task$ : Lists.orEmpty(self.tasks)) {
                            ctx.open(Boundary.key(keys$0.next(task$.id())));
                            ctx.write(C1);
                            ctx.text(task$.title());
                            ctx.write(C2);
                            ctx.close();
                        }
                        ctx.write(C3);
                        ctx.close();
                    }
                """, method(printed));
    }

    @Test
    void listKeyedByItsItem_givesTheItemToTheKeys() {
        var name = variable("name", VariableKind.LOOP_ITEM);
        var list = new ListPlan(new BoundaryId(0), variable("names", VariableKind.STATE), "name", "java.lang.String", ListKey.ITEM, Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(li(read(name, RefFacet.VALUE)))), null);
        var plan = unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list)));

        var printed = JavaRenderer.print("k3f9a", home(), plan);

        assertTrue(printed.contains("for (String name$ : Lists.orEmpty(self.names)) {"), printed);
        assertTrue(printed.contains("ctx.open(Boundary.key(keys$0.next(name$)));"), printed);
    }

    @Test
    void rowThatIsAComponent_callsItsRenderer_withAReferenceOfTheItem_atTheBoundaryOfTheKey() {
        var row = new RowComponent("app.ui.Card", List.of(
                new ValueArgument("ua.danyazero.obsession.api.list.Ref", TASK, List.of(new Target.Prop("task")))));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", "app.model.Task", new ListKey.Field("id"), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)), null);

        var printed = JavaRenderer.print("k3f9a", home(), unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));

        assertTrue(printed.contains("""
                        var items$0 = Lists.orEmpty(self.tasks);
                        var index$0 = 0;
                        for (Task task$ : items$0) {
                            Card$$Renderer.render(new Card(ctx.ref(task$, index$0, items$0.size())), ctx, Boundary.key(keys$0.next(task$.id())));
                            index$0++;
                        }
                """), printed);
    }

    @Test
    void listWhoseRowReadsThePosition_countsItsItems() {
        var position = new ConditionExpression(read(TASK, RefFacet.FIRST), string("first"),
                new ConditionExpression(read(TASK, RefFacet.LAST), string("last"), read(TASK, RefFacet.INDEX), AT), AT);
        var plan = unit("app.Home", list(0, variable("tasks", VariableKind.STATE), Set.of("position"), li(position)));

        assertEquals("""
                        ctx.write(C0);
                        var keys$0 = ctx.keys();
                        var items$0 = Lists.orEmpty(self.tasks);
                        var index$0 = 0;
                        for (Task task$ : items$0) {
                            ctx.write(C1);
                            ctx.text((index$0 == 0) ? "first" : (index$0 == items$0.size() - 1) ? "last" : index$0);
                            ctx.write(C2);
                            index$0++;
                        }
                        ctx.write(C3);
                """, body(JavaRenderer.print("k3f9a", home(), plan)));
    }

    @Test
    void listInTheRowOfAList_hasNamesOfItsOwn_andReadsThePositionOfTheOuterItem() {
        var tag = new VariableExpression("tag", VariableKind.LOOP_ITEM, AT);
        var inner = new ListPlan(new BoundaryId(0), new MemberExpression("tags", read(TASK, RefFacet.VALUE), AT),
                "tag", "app.model.Tag", new ListKey.Field("name"), Set.of(), new UnitPlan("app.Home", UnitKind.ITEM, List.of(
                li(binary(read(TASK, RefFacet.INDEX), BinaryOperator.ADD, new MemberExpression("name", tag, AT))))), null);
        var outer = list(0, variable("tasks", VariableKind.STATE), Set.of("position"),
                new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(inner)));

        var printed = JavaRenderer.print("k3f9a", home(), unit("app.Home", outer));

        assertTrue(printed.contains("""
                            var keys$1 = ctx.keys();
                            for (Tag tag$ : Lists.orEmpty(task$.tags())) {
                                ctx.open(Boundary.key(keys$1.next(tag$.name())));
                                ctx.write(C2);
                                ctx.text(index$0 + tag$.name());
                """), printed);
    }

    @Test
    void listWithAnEmptyView_isRejectedForNow() {
        var empty = new UnitPlan("app.Home", UnitKind.EMPTY, List.of(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of())));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", "app.model.Task", new ListKey.Field("id"),
                Set.of(), new UnitPlan("app.Home", UnitKind.ITEM, List.of(li(string("a")))), empty);

        assertThrows(IllegalArgumentException.class, () -> JavaRenderer.print("k3f9a", home(), unit("app.Home", list)));
    }

    static List<Arguments> argumentArguments = List.of(
            argumentSet("data", new ValueArgument("java.lang.String", variable("title", VariableKind.REACTIVE_PROP), List.of(new Target.Prop("title"))), "self.title"),
            argumentSet("seed", new ValueArgument("int", new LiteralExpression(1, LiteralKind.INT, AT), List.of(new Target.StateSeed("count"))), "1"),
            argumentSet("argument without a target", new ValueArgument("int", new LiteralExpression(2, LiteralKind.INT, AT), List.of()), "2"),
            argumentSet("callback", new ValueArgument("java.util.function.IntConsumer",
                    new HandlerExpression(List.of(variable("by", VariableKind.LOCAL)), new BlockExpression(List.of(), AT), AT),
                    List.of(new Target.Prop("onChange"))), "(p0$) -> { }"),
            argumentSet("callback of the parent", new ValueArgument("java.lang.Runnable", variable("onPress", VariableKind.PROP), List.of(new Target.Prop("onPress"))), "self.onPress"),
            argumentSet("view", new ViewArgument("app.ui.View", List.of()), "(View) null")
    );

    @ParameterizedTest
    @FieldSource("argumentArguments")
    void argumentOfAChild_isPrintedForTheServer(ArgumentPlan argument, String printed) {
        var plan = unit("app.Home", new ComponentPlan("app.Card", new BoundaryId(0), List.of(argument)));

        assertTrue(JavaRenderer.print("k3f9a", home(), plan).contains("new Card(" + printed + ")"), printed);
    }

    private static String method(String printed) {
        var start = printed.indexOf("    public static void render(");
        return printed.substring(start, printed.lastIndexOf("}\n"));
    }

    private static String body(String printed) {
        var lines = printed.lines()
                .filter(line -> line.startsWith("        ") && !line.contains("ctx.open(") && !line.contains("ctx.close()"))
                .toList();
        return String.join("\n", lines) + "\n";
    }

    private static String calls(String printed) {
        var lines = printed.lines()
                .filter(line -> line.startsWith("        ctx.") && !line.contains("ctx.open(") && !line.contains("ctx.close()"))
                .toList();
        return String.join("\n", lines) + "\n";
    }

    private static ComponentBlueprint home() {
        return component("app.Home", null, List.of(), List.of());
    }

    private static ComponentBlueprint component(String name, PageConfig page, List<StateField> state, List<PropField> props) {
        var simpleName = name.substring(name.lastIndexOf('.') + 1);
        return new ComponentBlueprint(name, simpleName, simpleName + ".java", !state.isEmpty(), page, state, props, List.of(), List.of(), null);
    }

    private static StateField state(String name) {
        return new StateField(name, "int", null);
    }

    private static UnitPlan unit(String owner, PlanNode root) {
        return new UnitPlan(owner, UnitKind.COMPONENT, List.of(root));
    }

    private static ListPlan list(int id, Expression source, Set<String> itemReads, PlanNode row) {
        return new ListPlan(new BoundaryId(id), source, "task", "app.model.Task", new ListKey.Field("id"), itemReads,
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)), null);
    }

    private static BoundElement li(Expression text) {
        return new BoundElement("li", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), List.of(), text);
    }

    private static RefRead read(Expression ref, RefFacet facet) {
        return new RefRead(ref, facet, AT);
    }

    private static UnitPlan branch(PlanNode root) {
        return new UnitPlan("app.Home", UnitKind.BRANCH, List.of(root));
    }

    private static Attribute attribute(String name, Expression value, AttributeKind kind) {
        return new Attribute(name, name, value, kind, AT);
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, AT);
    }

    private static BinaryExpression binary(Expression left, BinaryOperator operator, Expression right) {
        return new BinaryExpression(left, operator, right, AT);
    }
}
