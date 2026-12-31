package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.generator.FieldAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JavaRendererTest {

    private static final Position AT = Position.NONE;

    private static final VariableExpression TASK = new VariableExpression("task", VariableKind.LOOP_ITEM, AT);
    private static final TypeRef TASKS = TypeRef.reactiveList(TypeRef.declared("app.model", "Task"));

    @Test
    void counter_writesItsBoundary_itsState_andItsMarkup() {
        var component = component("app.Counter", null, List.of(state("count")), List.of());
        var plan = unit("app.Counter", new BoundElement("button", TagKind.NORMAL, new Address(0),
                List.of(attribute("class", string("big"), AttributeKind.CLASS)),
                List.of(), List.of(), null, List.of(),
                binary(string("n="), BinaryOperator.ADD, variable("count", VariableKind.STATE))));

        assertEquals("""
                package app;

                import ua.danyazero.obsession.runtime.Boundary;
                import ua.danyazero.obsession.runtime.Html;
                import ua.danyazero.obsession.runtime.RenderContext;

                public final class Counter$$Renderer {

                    private static final byte[] C0 = Html.bytes("<button class=\\"big\\" o:id=\\"0\\">");
                    private static final byte[] C1 = Html.bytes("</button>");

                    private Counter$$Renderer() { }

                    public static void render(Counter self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "k3f9a", s -> {
                            s.state("count", self.count);
                        });
                        ctx.write(C0);
                        ctx.text("n=" + self.count);
                        ctx.write(C1);
                        ctx.close();
                    }
                }
                """, JavaRenderer.print("k3f9a", component, plan, FieldAccess.DIRECT));
    }

    @Test
    void loaders_areCalledInTheirOrder_withTheirDependencies_beforeTheStateIsRead() {
        var component = new ComponentBlueprint("app.Tasks", "Tasks", "Tasks.java", false, null, null, List.of(state("count")), List.of(), List.of(),
                List.of(new Loader("load", List.of("app.service.TaskService", "java.time.Clock")), new Loader("count", List.of())), List.of(),
                List.of(), List.of(), List.of(), List.of(), null);
        var plan = unit("app.Tasks", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertEquals("""
                    public static void render(Tasks self, RenderContext ctx, Boundary at) throws Exception {
                        self.load(ctx.dependency(TaskService.class), ctx.dependency(Clock.class));
                        self.count();
                        ctx.open(at, "a1b2c", s -> {
                            s.state("count", self.count);
                        });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("a1b2c", component, plan, FieldAccess.DIRECT)));
    }

    @Test
    void queries_runAfterTheLoaders_inTheirOrder_throughTheMethodsOfTheActionsClass() {
        var length = new MemberExpression("length", variable("text", VariableKind.STATE), AT);
        var enabled = binary(length, BinaryOperator.GREATER, new LiteralExpression(2, LiteralKind.INT, AT));
        var string = TypeRef.declared("java.lang", "String");
        var component = new ComponentBlueprint("app.Search", "Search", "Search.java", false, null, null, List.of(state("text")), List.of(), List.of(),
                List.of(new Loader("load", List.of())),
                List.of(new QueryField("found", string, "found$k3f9a", List.of("app.service.Products", "java.time.Clock"),
                                List.of(new RunArgument("text", variable("text", VariableKind.STATE)), new RunArgument("shop", variable("shop", VariableKind.REACTIVE_PROP))), 300, enabled),
                        new QueryField("total", string, "total$m4x2b", List.of("app.service.Products"),
                                List.of(new RunArgument("found", new QueryData("found", AT))), 0, null)),
                List.of(), List.of(), List.of(), List.of(), null);
        var plan = unit("app.Search", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertEquals("""
                    public static void render(Search self, RenderContext ctx, Boundary at) throws Exception {
                        self.load();
                        ctx.query("app.Search.found", self.found, () -> self.text.length() > 2, () -> Search$$Actions.found$k3f9a(ctx.dependency(Products.class), ctx.dependency(Clock.class), self.text, self.shop));
                        ctx.query("app.Search.total", self.total, () -> Search$$Actions.total$m4x2b(ctx.dependency(Products.class), self.found.data()));
                        ctx.open(at, "a1b2c", s -> {
                            s.state("text", self.text);
                            s.query("found", self.found);
                            s.query("total", self.total);
                        });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("a1b2c", component, plan, FieldAccess.DIRECT)));
    }

    @Test
    void loadersOfAPage_areNotCalledByItsRenderer_becauseThePageShellCallsThemBeforeTheCommit() {
        var component = new ComponentBlueprint("app.Home", "Home", "Home.java", false, new PageConfig("/", "Home", "en", List.of()), null, List.of(), List.of(), List.of(),
                List.of(new Loader("load", List.of("app.service.TaskService"))), List.of(),
                List.of(), List.of(), List.of(), List.of(), null);
        var plan = unit("app.Home", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "a1b2c", s -> { });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("a1b2c", component, plan, FieldAccess.DIRECT)));
    }

    @Test
    void queriesOfAPage_areOnlyWrittenToItsRecord_becauseThePageShellRunsThem() {
        var component = new ComponentBlueprint("app.Home", "Home", "Home.java", false, new PageConfig("/", "Home", "en", List.of()), null, List.of(), List.of(), List.of(),
                List.of(), List.of(new QueryField("found", TypeRef.declared("java.lang", "String"), "found$k3f9a", List.of("app.service.Products"), List.of(), 0, null)),
                List.of(), List.of(), List.of(), List.of(), null);
        var plan = unit("app.Home", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "a1b2c", s -> {
                            s.query("found", self.found);
                        });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("a1b2c", component, plan, FieldAccess.DIRECT)));
    }

    @Test
    void componentWithoutState_writesAnEmptyStateWriter() {
        var component = component("app.Logo", null, List.of(), List.of(new PropField("title", TypeRef.declared("java.lang", "String"), false, null)));
        var plan = unit("app.Logo", new PlainElement("img", TagKind.VOID, List.of(attribute("alt", string("Logo"), AttributeKind.VALUE)), List.of(), List.of()));

        assertEquals("""
                    public static void render(Logo self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "a1b2c", s -> { });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("a1b2c", component, plan, FieldAccess.DIRECT)));
    }

    @Test
    void condition_isAnIfBetweenThePair_andABranchCountsItsBoundariesFromZero_andPushesTheClosingText() {
        var component = component("app.Home", null, List.of(state("open")), List.of());
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ShowPlan(new BoundaryId(1), variable("open", VariableKind.STATE),
                        branch(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new StaticText(string("yes"))))),
                        branch(new ComponentPlan("app.Badge", new BoundaryId(0), List.of()))))));

        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "k3f9a", s -> {
                            s.state("open", self.open);
                        });
                        ctx.write(C0);
                        ctx.push(C1);
                        if (self.open) {
                            ctx.write(C2);
                        } else {
                            Badge$$Renderer.render(new Badge(), ctx, Boundary.id(0));
                        }
                        ctx.pop();
                        ctx.write(C1);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("k3f9a", component, plan, FieldAccess.DIRECT)));
    }

    @Test
    void conditionWithAnEmptyFalseBranch_hasNoElse() {
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ShowPlan(new BoundaryId(0), variable("open", VariableKind.STATE),
                        branch(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of())),
                        new UnitPlan("app.Home", UnitKind.BRANCH, List.of())))));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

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
        var component = component("app.Home", new PageConfig("/", "Home", "en", List.of()), List.of(state("count")), List.of(
                new PropField("user", TypeRef.declared("java.lang", "String"), false, null),
                new PropField("onSave", TypeRef.declared("java.lang", "Runnable"), true, null)));
        var plan = unit("app.Home", new PlainElement("main", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "k3f9a", s -> {
                            s.state("count", self.count);
                            s.prop("user", self.user);
                        });
                        ctx.write(C0);
                        ctx.close();
                    }
                """, method(JavaRenderer.print("k3f9a", component, plan, FieldAccess.DIRECT)));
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
        var plan = unit("app.Home", new BoundElement("input", TagKind.VOID, new Address(0), List.of(attribute), List.of(), List.of(), null, List.of(), null));

        assertEquals("""
                        ctx.write(C0);
                        %s
                        ctx.write(C1);
                """.formatted(call), calls(JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT)));
    }

    @Test
    void styles_writeTheConstantDeclarationsFirst_thenTheDynamicOnes() {
        var plan = unit("app.Home", new BoundElement("div", TagKind.NORMAL, new Address(0), List.of(), List.of(),
                List.of(new StyleVariable("--width", variable("width", VariableKind.STATE)), new StyleVariable("--color", string("red"))), null,
                List.of(), null));
        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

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
        var plan = unit("app.Home", new BoundElement("p", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(),
                new EnumConstantExpression("app.model.Status", "DONE", AT)));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertTrue(printed.contains("import app.model.Status;\n"), printed);
        assertTrue(printed.contains("ctx.text(Status.DONE);"), printed);
    }

    @Test
    void unitThatIsNotAComponent_isRejected() {
        var plan = new UnitPlan("app.Home", UnitKind.SLOT, List.of(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of())));

        assertThrows(IllegalArgumentException.class, () -> JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT));
    }

    @Test
    void planOfAnotherComponent_isRejected() {
        var plan = unit("app.Other", new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of()));

        assertThrows(IllegalArgumentException.class, () -> JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT));
    }

    @Test
    void childComponent_isRenderedByItsRenderer_withANewInstance_atItsBoundary_betweenThePushAndThePop() {
        var child = new ComponentPlan("app.ui.Counter", new BoundaryId(0), List.of(
                new ValueArgument(variable("count", VariableKind.STATE), List.of(new Target.StateSeed("start"))),
                new ValueArgument(string("Add"), List.of(new Target.Prop("label")))));
        var plan = unit("app.Home", new PlainElement("main", TagKind.NORMAL, List.of(), List.of(), List.of(child)));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertTrue(printed.contains("import app.ui.Counter;\n"), printed);
        assertTrue(printed.contains("import app.ui.Counter$$Renderer;\n"), printed);
        assertTrue(printed.contains("C1 = Html.bytes(\"</main>\");"), printed);
        assertEquals("""
                        ctx.write(C0);
                        ctx.push(C1);
                        Counter$$Renderer.render(new Counter(self.count, "Add"), ctx, Boundary.id(0));
                        ctx.pop();
                        ctx.write(C1);
                """, body(printed));
    }

    @Test
    void contentOfASlot_isALambdaBeforeTheChild_thatWritesTheBoundaryOfTheCaller() {
        var header = new TextContent("header", new BoundaryId(1), variable("count", VariableKind.STATE));
        var body = new FragmentContent("body", new BoundaryId(2), new UnitPlan("app.Home", UnitKind.SLOT, List.of(
                new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new StaticText(string("hi")))))));
        var panel = new ComponentPlan("app.Panel", new BoundaryId(0), List.of(
                new ViewArgument(TypeRef.declared("ua.danyazero.obsession.api.view", "ReactiveChild"), List.of(header)),
                new ViewArgument(TypeRef.declared("ua.danyazero.obsession.api.view", "ReactiveChild"), List.of(body))));
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(panel)));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertTrue(printed.contains("import ua.danyazero.obsession.runtime.Content;\n"), printed);
        assertTrue(printed.contains("C2 = Html.bytes(\"<p>hi</p>\");"), printed);
        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "k3f9a", s -> { });
                        ctx.write(C0);
                        ctx.push(C1);
                        Content content0 = () -> {
                            ctx.openContent("k3f9a", 1);
                            ctx.text(self.count);
                            ctx.close();
                        };
                        Content content1 = () -> {
                            ctx.openContent("k3f9a", 2);
                            ctx.write(C2);
                            ctx.close();
                        };
                        Panel$$Renderer.render(new Panel((ReactiveChild) content0, (ReactiveChild) content1), ctx, Boundary.id(0));
                        ctx.pop();
                        ctx.write(C1);
                        ctx.close();
                    }
                """, method(printed));
    }

    @Test
    void contentInsideAContent_getsANameOfItsOwn() {
        var inner = new TextContent("body", new BoundaryId(1), variable("count", VariableKind.STATE));
        var card = new ComponentPlan("app.Card", new BoundaryId(0), List.of(new ViewArgument(TypeRef.declared("app", "View"), List.of(inner))));
        var outer = new FragmentContent("body", new BoundaryId(1), new UnitPlan("app.Home", UnitKind.SLOT, List.of(card)));
        var plan = unit("app.Home", new ComponentPlan("app.Panel", new BoundaryId(0), List.of(new ViewArgument(TypeRef.declared("app", "View"), List.of(outer)))));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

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
                        ctx.push(C1);
                        ((Content) self.body).write();
                        ctx.pop();
                        ctx.write(C1);
                """, body(JavaRenderer.print("h77c1", panel, plan, FieldAccess.DIRECT)));
    }

    @Test
    void list_isALoopBetweenThePair_andEachRowOpensTheBoundaryOfItsKey() {
        var row = li(new MemberExpression("title", read(TASK, RefFacet.VALUE), AT));
        var plan = unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(
                list(0, variable("tasks", VariableKind.STATE), Set.of(), row))));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertTrue(printed.contains("import app.model.Task;\n"), printed);
        assertTrue(printed.contains("C0 = Html.bytes(\"<ul><!--$ id=0-->\");"), printed);
        assertTrue(printed.contains("C1 = Html.bytes(\"<!--/--></ul>\");"), printed);
        assertTrue(printed.contains("C2 = Html.bytes(\"<li o:id=\\\"0\\\">\");"), printed);
        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "k3f9a", s -> { });
                        ctx.write(C0);
                        ctx.push(C1);
                        var keys$0 = ctx.keys();
                        for (Task task$ : self.tasks) {
                            ctx.open(Boundary.key(keys$0.next(task$.id())));
                            ctx.write(C2);
                            ctx.text(task$.title());
                            ctx.write(C3);
                            ctx.close();
                        }
                        ctx.pop();
                        ctx.write(C1);
                        ctx.close();
                    }
                """, method(printed));
    }

    @Test
    void listKeyedByItsItem_givesTheItemToTheKeys() {
        var name = variable("name", VariableKind.LOOP_ITEM);
        var list = new ListPlan(new BoundaryId(0), variable("names", VariableKind.STATE), "name", TypeRef.declared("java.lang", "String"), ListKey.ITEM, Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(li(read(name, RefFacet.VALUE)))));
        var plan = unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list)));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertTrue(printed.contains("for (String name$ : self.names) {"), printed);
        assertTrue(printed.contains("ctx.open(Boundary.key(keys$0.next(name$)));"), printed);
    }

    @Test
    void rowThatIsAComponent_callsItsRenderer_withAReferenceOfTheItem_atTheBoundaryOfTheKey() {
        var row = new RowComponent("app.ui.Card", List.of(
                new ValueArgument(TASK, List.of(new Target.Prop("task")))));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app.model", "Task"), new ListKey.Field("id"), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)));

        var printed = JavaRenderer.print("k3f9a", home(), unit("app.Home", new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))), FieldAccess.DIRECT);

        assertTrue(printed.contains("""
                        var items$0 = self.tasks;
                        var next$0 = 0;
                        for (Task task$ : items$0) {
                            var index$0 = next$0++;
                            Card$$Renderer.render(new Card(ctx.ref(task$, index$0, items$0.size())), ctx, Boundary.key(keys$0.next(task$.id())));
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
                        ctx.push(C1);
                        var keys$0 = ctx.keys();
                        var items$0 = self.tasks;
                        var next$0 = 0;
                        for (Task task$ : items$0) {
                            var index$0 = next$0++;
                            ctx.write(C2);
                            ctx.text((index$0 == 0) ? "first" : (index$0 == items$0.size() - 1) ? "last" : index$0);
                            ctx.write(C3);
                        }
                        ctx.pop();
                        ctx.write(C1);
                """, body(JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT)));
    }

    @Test
    void listInTheRowOfAList_hasNamesOfItsOwn_andReadsThePositionOfTheOuterItem() {
        var tag = new VariableExpression("tag", VariableKind.LOOP_ITEM, AT);
        var inner = new ListPlan(new BoundaryId(0), new MemberExpression("tags", read(TASK, RefFacet.VALUE), AT),
                "tag", TypeRef.declared("app.model", "Tag"), new ListKey.Field("name"), Set.of(), new UnitPlan("app.Home", UnitKind.ITEM, List.of(
                li(binary(read(TASK, RefFacet.INDEX), BinaryOperator.ADD, new MemberExpression("name", tag, AT))))));
        var outer = list(0, variable("tasks", VariableKind.STATE), Set.of("position"),
                new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(inner)));

        var printed = JavaRenderer.print("k3f9a", home(), unit("app.Home", outer), FieldAccess.DIRECT);

        assertTrue(printed.contains("""
                            ctx.write(C2);
                            ctx.push(C3);
                            var keys$1 = ctx.keys();
                            for (Tag tag$ : task$.tags()) {
                                ctx.open(Boundary.key(keys$1.next(tag$.name())));
                                ctx.write(C4);
                                ctx.text(index$0 + tag$.name());
                """), printed);
    }

    @Test
    void conditionWithoutABoundaryInItsBranches_pushesNothing() {
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ShowPlan(new BoundaryId(0), variable("open", VariableKind.STATE),
                        branch(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new StaticText(string("yes"))))),
                        new UnitPlan("app.Home", UnitKind.BRANCH, List.of())))));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertFalse(printed.contains("ctx.push("), printed);
        assertFalse(printed.contains("ctx.pop()"), printed);
    }

    @Test
    void childAtTheRoot_pushesNothing() {
        var plan = unit("app.Home", new ComponentPlan("app.Badge", new BoundaryId(0), List.of()));

        assertEquals("""
                        Badge$$Renderer.render(new Badge(), ctx, Boundary.id(0));
                """, body(JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT)));
    }

    @Test
    void sameMarkup_isOneConstant() {
        var plan = unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new ComponentPlan("app.Badge", new BoundaryId(0), List.of()))),
                new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new ComponentPlan("app.Badge", new BoundaryId(1), List.of()))))));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertEquals("""
                        ctx.write(C0);
                        ctx.push(C1);
                        Badge$$Renderer.render(new Badge(), ctx, Boundary.id(0));
                        ctx.pop();
                        ctx.write(C2);
                        ctx.push(C1);
                        Badge$$Renderer.render(new Badge(), ctx, Boundary.id(1));
                        ctx.pop();
                        ctx.write(C1);
                """, body(printed));
        assertTrue(printed.contains("C1 = Html.bytes(\"</p></div>\");"), printed);
        assertTrue(printed.contains("C2 = Html.bytes(\"</p><p>\");"), printed);
        assertFalse(printed.contains("C3"), printed);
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

    @Test
    void localsOfRender_areDeclaredWithTheirTypes_afterTheOpenOfTheComponent_andAReadIsTheName() {
        var t = variable("t", VariableKind.LOCAL);
        var open = new ListQuery(variable("tasks", VariableKind.STATE), List.of(
                new ListStage.Where(t, new UnaryExpression(UnaryOperator.NOT, new MemberExpression("done", t, AT), AT)),
                new ListStage.SortedBy("title")), AT);
        var size = new ListSize(variable("open", VariableKind.DERIVED), AT);
        var row = new ElementNode("li", TagKind.NORMAL, List.of(), List.of(), List.of(), null,
                List.of(new TextNode(new MemberExpression("title", read(TASK, RefFacet.VALUE), AT), AT)), AT);
        var view = new LetExpression(List.of(local("open", TASKS, open), local("count", new TypeRef.Primitive(PrimitiveKind.LONG), size)),
                new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(
                        new TextNode(binary(variable("count", VariableKind.DERIVED), BinaryOperator.ADD, string(" open")), AT),
                        new EachNode(variable("open", VariableKind.DERIVED), TASK, TypeRef.declared("app.model", "Task"), row, new ListKey.Field("id"), AT)), AT), AT);

        var printed = JavaRenderer.print("k3f9a", home(), PlanBuilder.componentPlan("app.Home", view), FieldAccess.DIRECT);

        assertEquals("""
                    public static void render(Home self, RenderContext ctx, Boundary at) throws Exception {
                        ctx.open(at, "k3f9a", s -> { });
                        ReactiveList<Task> open$ = self.tasks.where(t$ -> !t$.done()).sortedBy($it -> $it.title());
                        long count$ = open$.size();
                        ctx.write(C0);
                        ctx.text(count$ + " open");
                        ctx.write(C1);
                        ctx.push(C2);
                        var keys$0 = ctx.keys();
                        for (Task task$ : open$) {
                            ctx.open(Boundary.key(keys$0.next(task$.id())));
                            ctx.write(C3);
                            ctx.text(task$.title());
                            ctx.write(C4);
                            ctx.close();
                        }
                        ctx.pop();
                        ctx.write(C2);
                        ctx.close();
                    }
                """, method(printed));
    }

    @Test
    void localsOfABranchAndOfARow_areDeclaredAtTheStartOfTheirMarkup() {
        var done = new MemberExpression("done", read(TASK, RefFacet.VALUE), AT);
        var row = new UnitPlan("app.Home", UnitKind.ITEM, List.of(new LocalPlan("done", new TypeRef.Primitive(PrimitiveKind.BOOLEAN), done)),
                List.of(li(variable("done", VariableKind.DERIVED))));
        var list = new ListPlan(new BoundaryId(0), variable("tasks", VariableKind.STATE), "task", TypeRef.declared("app.model", "Task"), new ListKey.Field("id"), Set.of("value"), row);
        var branch = new UnitPlan("app.Home", UnitKind.BRANCH, List.of(new LocalPlan("label", TypeRef.declared("java.lang", "String"), variable("title", VariableKind.STATE))),
                List.of(new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(list))));
        var show = new ShowPlan(new BoundaryId(0), variable("open", VariableKind.STATE), branch, new UnitPlan("app.Home", UnitKind.BRANCH, List.of()));

        var printed = JavaRenderer.print("k3f9a", home(), unit("app.Home", new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(show))), FieldAccess.DIRECT);

        assertTrue(printed.contains("""
                        if (self.open) {
                            String label$ = self.title;
                            ctx.write(C2);
                            ctx.push(C3);
                            var keys$0 = ctx.keys();
                            for (Task task$ : self.tasks) {
                                ctx.open(Boundary.key(keys$0.next(task$.id())));
                                boolean done$ = task$.done();
                                ctx.write(C4);
                                ctx.text(done$);
                """), printed);
    }

    @Test
    void localList_keepsTheNullOfAPropAndOfAState() {
        var plan = new UnitPlan("app.Home", UnitKind.COMPONENT,
                List.of(new LocalPlan("q$0", TASKS, variable("tasks", VariableKind.REACTIVE_PROP)),
                        new LocalPlan("q$1", TASKS, variable("mine", VariableKind.STATE))),
                List.of(li(binary(new ListSize(variable("q$0", VariableKind.DERIVED), AT), BinaryOperator.ADD, new ListSize(variable("q$1", VariableKind.DERIVED), AT)))));

        var printed = JavaRenderer.print("k3f9a", home(), plan, FieldAccess.DIRECT);

        assertTrue(printed.contains("""
                        ReactiveList<Task> q$0 = self.tasks;
                        ReactiveList<Task> q$1 = self.mine;
                        ctx.write(C0);
                        ctx.text(q$0.size() + q$1.size());
                """), printed);
    }

    private static LocalBinding local(String name, TypeRef type, Expression value) {
        return new LocalBinding(name, type, type, value, AT);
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
        return new ComponentBlueprint(name, simpleName, simpleName + ".java", !state.isEmpty(), page, null, state, props, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
    }

    private static StateField state(String name) {
        return new StateField(name, new TypeRef.Primitive(PrimitiveKind.INT), null);
    }

    private static UnitPlan unit(String owner, PlanNode root) {
        return new UnitPlan(owner, UnitKind.COMPONENT, List.of(root));
    }

    private static ListPlan list(int id, Expression source, Set<String> itemReads, PlanNode row) {
        return new ListPlan(new BoundaryId(id), source, "task", TypeRef.declared("app.model", "Task"), new ListKey.Field("id"), itemReads,
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(row)));
    }

    private static BoundElement li(Expression text) {
        return new BoundElement("li", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(), text);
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
