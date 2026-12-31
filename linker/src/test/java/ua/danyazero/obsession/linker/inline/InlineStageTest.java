package ua.danyazero.obsession.linker.inline;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.StatusFacet;
import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class InlineStageTest {

    private static final VariableExpression TASKS = new VariableExpression("tasks", VariableKind.STATE, at(1));
    private static final VariableExpression TASK = new VariableExpression("task", VariableKind.LOOP_ITEM, at(1));
    private static final VariableExpression TITLE = new VariableExpression("title", VariableKind.STATE, at(1));

    private final Diagnostics diagnostics = new Diagnostics();

    @Test
    void componentWithoutState_isPlacedIntoItsParent() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5)),
                component("app.Badge", text(lit("new"))));

        assertEquals(div(div(text(lit("new")))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void sameComponentUsedTwice_isPlacedTwice() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5), ref("app.Badge", 6)),
                component("app.Badge", text(lit("new"))));

        assertEquals(div(div(text(lit("new"))), div(text(lit("new")))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void placedNodes_keepTheirOwnPositions() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 50)),
                component("app.Badge", text(lit("x"))));

        var element = assertInstanceOf(ElementNode.class, inlined.viewOf("app.Home"));
        assertFalse(element.children().isEmpty());
        var badge = assertInstanceOf(ElementNode.class, element.children().getFirst());
        assertFalse(badge.children().isEmpty());
        assertEquals(at(2), badge.children().getFirst().position());
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void placedComponents_arePlacedInsideEachOther() {
        var inlined = inline("app.A",
                component("app.A", ref("app.B", 1)),
                component("app.B", ref("app.C", 1)),
                component("app.C", text(lit("deep"))));

        assertEquals(div(div(div(text(lit("deep"))))), inlined.viewOf("app.A"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void propRead_isReplacedEveryTime() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Pair", 5, arg("x", lit("v")))),
                component("app.Pair", text(prop("x")), text(prop("x"))));

        assertEquals(div(div(text(lit("v")), text(lit("v")))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void propRead_becomesTheValueTheParentPassed() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi")))),
                component("app.Badge", text(prop("label"))));

        assertEquals(div(div(text(lit("hi")))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void checkOfAProp_isLeftOut_whenTheValueThatTheParentPassedIsNeverNull() {
        var title = new MemberExpression("title", new NonNull(prop("task")), at(8));

        var inlined = inline("app.Home",
                component("app.Home", ref("app.Card", 5, arg("task", TITLE)), ref("app.Card", 6, arg("task", valueOf("task", 6)))),
                component("app.Card", text(title)));

        var expected = div(
                div(text(new MemberExpression("title", new NonNull(TITLE), at(8)))),
                div(text(new MemberExpression("title", valueOf("task", 6), at(8)))));
        assertEquals(expected, inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void compoundValue_isParenthesizedWhereItIsPlaced() {
        var a = new VariableExpression("a", VariableKind.LOCAL, at(7));
        var sum = new BinaryExpression(a, BinaryOperator.ADD, a, at(7));
        var twice = new BinaryExpression(prop("x"), BinaryOperator.MULTIPLY, lit("2"), at(8));

        var inlined = inline("app.Home",
                component("app.Home", ref("app.Twice", 5, arg("x", sum))),
                component("app.Twice", text(twice)));

        var expected = div(div(text(
                new BinaryExpression(new ParenthesisExpression(sum), BinaryOperator.MULTIPLY, lit("2"), at(8)))));
        assertEquals(expected, inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void propPassedOn_isReplacedAtEveryLevel() {
        var inlined = inline("app.A",
                component("app.A", ref("app.B", 1, arg("x", lit("v")))),
                component("app.B", ref("app.C", 1, arg("y", prop("x")))),
                component("app.C", text(prop("y"))));

        assertEquals(div(div(div(text(lit("v"))))), inlined.viewOf("app.A"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void propsOfTheRoot_stayAsTheyAre() {
        var inlined = inline("app.Page", component("app.Page", text(prop("title"))));

        assertEquals(div(text(prop("title"))), inlined.viewOf("app.Page"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void propWithoutAValue_isReported_atBothPlaces() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5)),
                component("app.Badge", text(prop("label"))));

        assertEquals(List.of(ErrorCode.LINK_INLINE_PROP_MISSING), codes());
        var problem = diagnostics.problems().getFirst();
        assertEquals(ErrorCode.LINK_INLINE_PROP_MISSING, problem.code());
        assertEquals(List.of("app.Badge", "label"), problem.args());
        assertEquals(List.of(new Frame("app.Badge", "Badge.java", at(4)), new Frame("app.Home", "Home.java", at(5))),
                problem.trail());
        assertEquals(div(div(text(prop("label")))), inlined.viewOf("app.Home"));
    }

    @Test
    void componentWithState_staysAReference_andGetsAViewOfItsOwn() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Counter", 5, arg("start", lit("1")))),
                stateful("app.Counter", ref("app.Badge", 2)),
                component("app.Badge", text(lit("b"))));

        var reference = assertInstanceOf(ComponentReference.class,
                ((ElementNode) inlined.viewOf("app.Home")).children().getFirst());
        assertEquals("app.Counter", reference.qualifiedName());
        assertEquals(List.of(arg("start", lit("1"))), reference.arguments());

        assertEquals(div(div(text(lit("b")))), inlined.viewOf("app.Counter"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void componentWithAServerHandler_staysAReference_andGetsAViewOfItsOwn() {
        var run = new ServerRun("app.Remove", "onClick$abcdef", 0, 0, List.of(), List.of(), false, at(2));
        var handler = new HandlerExpression(null, List.of(), run, at(2));

        var inlined = inline("app.Home",
                component("app.Home", ref("app.Remove", 1)),
                component("app.Remove", ref("app.Button", 2, arg("onPress", handler))),
                component("app.Button"));

        assertEquals(List.of("app.Home", "app.Remove"), List.copyOf(inlined.views().keySet()));
        assertInstanceOf(ComponentReference.class, ((ElementNode) inlined.viewOf("app.Home")).children().getFirst());
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void componentThatReadsAStatus_staysAReference_soItsStatusIsNotTheStatusOfTheParent() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Saving", 1)),
                component("app.Saving", text(new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, at(2)))));

        assertEquals(List.of("app.Home", "app.Saving"), List.copyOf(inlined.views().keySet()));
        assertInstanceOf(ComponentReference.class, ((ElementNode) inlined.viewOf("app.Home")).children().getFirst());
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void componentWithAWidgetRef_staysAReference_soEachPlaceHasAWidgetOfItsOwn() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Chart", 1), ref("app.Chart", 2)),
                withWidget("app.Chart", "chart"));

        assertEquals(List.of("app.Home", "app.Chart"), List.copyOf(inlined.views().keySet()));
        assertEquals(div(ref("app.Chart", 1), ref("app.Chart", 2)), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void valueOfABoundaryProp_isSubstitutedWhenTheParentIsPlaced() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Card", 1, arg("title", lit("t")))),
                component("app.Card", ref("app.Counter", 2, arg("start", prop("title")))),
                stateful("app.Counter"));

        var reference = (ComponentReference) ((ElementNode) ((ElementNode) inlined.viewOf("app.Home")).children().getFirst())
                .children().getFirst();
        assertEquals(List.of(arg("start", lit("t"))), reference.arguments());
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void readAndAssignmentOfABoundField_becomeOperationsOnThePlaceOfTheParent() {
        var value = bound("value", 3);
        var handler = new HandlerExpression(null, List.of(), new AssignmentExpression(value, lit("x"), at(3)), at(3));
        var inlined = inline("app.Profile",
                stateful("app.Profile", ref("app.TextField", 1, place("value", TITLE))),
                component("app.TextField", text(value), ref("app.Input", 3, arg("onInput", handler))),
                stateful("app.Input"));

        var assigned = new HandlerExpression(null, List.of(), new AssignmentExpression(TITLE, lit("x"), at(3)), at(3));
        assertEquals(div(div(text(TITLE), ref("app.Input", 3, arg("onInput", assigned)))), inlined.viewOf("app.Profile"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void boundFieldPassedOn_isThePlaceOfTheFirstOwner_atEveryLevel() {
        var inlined = inline("app.Profile",
                stateful("app.Profile", ref("app.LabeledField", 1, place("value", TITLE))),
                component("app.LabeledField", ref("app.TextField", 2, place("value", bound("value", 2)))),
                component("app.TextField", text(bound("value", 3))));

        assertEquals(div(div(div(text(TITLE)))), inlined.viewOf("app.Profile"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void boundFieldOfABoundary_staysItsOwnPlace_inThePlacedChild() {
        var inlined = inline("app.Profile",
                stateful("app.Profile", ref("app.Form", 1, place("value", TITLE))),
                stateful("app.Form", ref("app.TextField", 2, place("value", bound("value", 2)))),
                component("app.TextField", text(bound("value", 3))));

        assertEquals(div(div(text(bound("value", 2)))), inlined.viewOf("app.Form"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void boundFieldGivenAComponentOfARowItem_becomesThatPlaceOfTheRow_inReadsAndWrites() {
        var title = new ItemPlace(item("task", 1), List.of("title"), at(1));
        var value = bound("value", 3);
        var handler = new HandlerExpression(null, List.of(), new AssignmentExpression(value, lit("x"), at(3)), at(3));
        var inlined = inline("app.Home",
                stateful("app.Home", row("task", ref("app.TextField", 1, place("value", title)))),
                component("app.TextField", text(value), ref("app.Input", 3, arg("onInput", handler))),
                stateful("app.Input"));

        var assigned = new HandlerExpression(null, List.of(), new AssignmentExpression(title, lit("x"), at(3)), at(3));
        assertEquals(div(row("task", div(text(title), ref("app.Input", 3, arg("onInput", assigned))))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void views_areTheRootAndTheBoundariesOnly() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 1), ref("app.Counter", 2)),
                component("app.Badge"),
                stateful("app.Counter"));

        assertEquals(List.of("app.Home", "app.Counter"), List.copyOf(inlined.views().keySet()));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void rootWithState_isItsOwnBoundary() {
        var inlined = inline("app.Page",
                stateful("app.Page", ref("app.Badge", 1)),
                component("app.Badge", text(lit("b"))));

        assertEquals(List.of("app.Page"), List.copyOf(inlined.views().keySet()));
        assertEquals(div(div(text(lit("b")))), inlined.viewOf("app.Page"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void cycle_isRejected_becauseTheCycleStageRunsBeforeTheInlineStage() {
        assertThrows(IllegalStateException.class, () -> inline("app.A",
                component("app.A", ref("app.B", 5)),
                component("app.B", ref("app.A", 6))));
    }

    @Test
    void unitMissingFromTheClosure_staysAReference_withoutAnotherProblem() {
        var inlined = inline("app.Home", component("app.Home", ref("app.Gone", 1)));

        assertEquals(List.of(), diagnostics.problems());
        var element = assertInstanceOf(ElementNode.class, inlined.viewOf("app.Home"));
        assertFalse(element.children().isEmpty());
        assertInstanceOf(ComponentReference.class, element.children().getFirst());
    }

    @Test
    void slot_isFilledWithTheContentTheParentPassed() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Panel", 5, arg("content", text(lit("hi"))))),
                component("app.Panel", text(lit("title")), slot("content"))
        );

        assertEquals(div(div(text(lit("title")), text(lit("hi")))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void slotsOfDifferentNames_areFilledByName() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Card", 5,
                        arg("body", text(lit("b"))), arg("header", text(lit("h"))))),
                component("app.Card", slot("header"), slot("body")));

        assertEquals(div(div(text(lit("h")), text(lit("b")))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void slotPassedOn_isFilledAtEveryLevel() {
        var inlined = inline("app.A",
                component("app.A", ref("app.Outer", 1, arg("content", text(lit("deep"))))),
                component("app.Outer", ref("app.Inner", 1, arg("content", slot("content")))),
                component("app.Inner", slot("content")));

        assertEquals(div(div(div(text(lit("deep"))))), inlined.viewOf("app.A"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void slotWithoutContent_isReported() {
        inline("app.Home",
                component("app.Home", ref("app.Panel", 5)),
                component("app.Panel", slot("content")));

        assertEquals(List.of(ErrorCode.LINK_SLOT_CONTENT_MISSING), codes());
        var problem = diagnostics.problems().getFirst();
        assertEquals(List.of("app.Panel", "content"), problem.args());
        assertEquals(List.of(new Frame("app.Home", "Home.java", at(5))), problem.trail());
    }

    @Test
    void slotContent_keepsTheStateOfTheCaller() {
        var count = new VariableExpression("count", VariableKind.STATE, at(9));

        var inlined = inline("app.Home",
                component("app.Home", ref("app.Panel", 5, arg("content", text(count)))),
                component("app.Panel", slot("content")));

        assertEquals(div(div(text(count))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void slotContent_isNotCapturedByThePropsOfTheWrapper() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Mid", 1, arg("x", lit("mid")))),
                component("app.Mid", ref("app.Panel", 2, arg("x", lit("panel")), arg("content", text(prop("x"))))),
                component("app.Panel", text(prop("x")), slot("content")));

        assertEquals(div(div(div(text(lit("panel")), text(lit("mid"))))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void statefulWrapperWithoutContent_isReported() {
        inline("app.Home",
                component("app.Home", ref("app.Panel", 5)),
                stateful("app.Panel", slot("content")));

        assertEquals(List.of(ErrorCode.LINK_SLOT_CONTENT_MISSING), codes());
    }

    @Test
    void statefulWrapper_keepsTheContentAsAPropAndTheSlotInItsView() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Panel", 5, arg("content", text(lit("hi"))))),
                stateful("app.Panel", slot("content")));

        var reference = assertInstanceOf(ComponentReference.class,
                ((ElementNode) inlined.viewOf("app.Home")).children().getFirst());
        assertEquals(List.of(arg("content", text(lit("hi")))), reference.arguments());
        assertEquals(div(slot("content")), inlined.viewOf("app.Panel"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void unboundArgumentOfABoundary_getsTheValueThatTheParentPassed() {
        var counter = new ComponentReference("app.Counter", List.of(
                new Argument(TypeRef.declared("java.lang", "String"), TypeRef.declared("java.lang", "String"), prop("title"), List.of())), at(2));
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Card", 1, arg("title", lit("t")))),
                component("app.Card", counter),
                stateful("app.Counter"));

        var reference = (ComponentReference) ((ElementNode) ((ElementNode) inlined.viewOf("app.Home")).children().getFirst())
                .children().getFirst();
        assertEquals(List.of(new Argument(TypeRef.declared("java.lang", "String"), TypeRef.declared("java.lang", "String"), lit("t"), List.of())), reference.arguments());
        assertEquals(List.of(), diagnostics.problems());
    }

    private Inlined inline(String root, Unit... units) {
        return InlineStage.of(root, ClosureStage.of(root, source(units), new Diagnostics()), diagnostics);
    }


    static List<Arguments> fieldReadArguments = List.of(
            argumentSet("in a text", text(field("label"))),
            argumentSet("in a nested element", div(text(field("label")))),
            argumentSet("in an argument of a child", ref("app.Logo", 3, arg("title", field("label")))),
            argumentSet("in an argument of a boundary", ref("app.Counter", 3, arg("start", field("label")))),
            argumentSet("in a handler", ref("app.Counter", 3, arg("onPress", new HandlerExpression(null, List.of(), field("label"), at(3))))),
            argumentSet("in a condition", new ConditionExpression(field("label"), text(lit("a")), text(lit("b")), at(3))),
            argumentSet("in a row of a list", new EachNode(TASKS, TASK, TypeRef.declared("app", "Task"), text(field("label")), new ListKey.Field("id"), at(3)))
    );

    @ParameterizedTest
    @FieldSource("fieldReadArguments")
    void componentThatReadsAField_isAnError_andStaysAReference(Expression read) {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5)),
                component("app.Badge", read),
                component("app.Logo"));

        assertEquals(List.of("app.Home", "app.Badge"), List.copyOf(inlined.views().keySet()));
        assertEquals(div(ref("app.Badge", 5)), inlined.viewOf("app.Home"));
        assertEquals(List.of(new Problem(
                ErrorCode.LINK_FIELD_WITHOUT_STATE,
                List.of("app.Badge", "label"),
                Severity.ERROR,
                List.of(new Frame("app.Badge", "Badge.java", at(4)))
        )), diagnostics.problems());
    }

    @Test
    void fieldPassedToAPlacedChild_isReportedInTheComponentThatReadsIt() {
        inline("app.Home",
                component("app.Home", ref("app.Badge", 5, arg("label", field("title")))),
                component("app.Badge", text(prop("label"))));

        assertEquals(List.of(List.of("app.Home", "title")), args());
    }

    @Test
    void fieldThatTheConditionOfAQueryReads_isReported() {
        inline("app.Home",
                component("app.Home", ref("app.Search", 5)),
                queryingWhen("app.Search", field("ready"), text(lit("a"))));

        assertEquals(List.of(List.of("app.Search", "ready")), args());
    }

    @Test
    void fieldReadsOfAComponentWithState_areReported_inTheOrderOfTheView() {
        inline("app.Home",
                component("app.Home", ref("app.Counter", 5)),
                stateful("app.Counter", text(field("a")), div(text(field("b"))), text(field("a"))));

        assertEquals(List.of(List.of("app.Counter", "a"), List.of("app.Counter", "b"), List.of("app.Counter", "a")), args());
    }

    static List<Arguments> nameOfTheViewArguments = List.of(
            argumentSet("local", VariableKind.LOCAL),
            argumentSet("item of a list", VariableKind.LOOP_ITEM),
            argumentSet("event", VariableKind.EVENT)
    );

    @ParameterizedTest
    @FieldSource("nameOfTheViewArguments")
    void componentThatReadsANameOfItsView_isPlaced(VariableKind kind) {
        var read = text(new VariableExpression("x", kind, at(4)));
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5)),
                component("app.Badge", read));

        assertEquals(List.of("app.Home"), List.copyOf(inlined.views().keySet()));
        assertEquals(div(div(read)), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    static List<Arguments> convertedValues = List.of(
            argumentSet("wider number", new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.DOUBLE), true),
            argumentSet("null", new TypeRef.Null(), TypeRef.declared("java.lang", "String"), true),
            argumentSet("same number", new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.INT), false)
    );

    @ParameterizedTest
    @FieldSource("convertedValues")
    void argumentWhoseTypeIsNotTheTypeOfTheField_isDeclaredWithTheTypeOfTheField(TypeRef valueType, TypeRef fieldType, boolean isDeclared) {
        var argument = new Argument(valueType, valueType, TITLE, List.of(new Target.Prop("x")));
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Half", 5, argument)),
                withProp("app.Half", new PropField("x", fieldType, false, null), text(prop("x"))));

        var expected = isDeclared
                ? new LetExpression(List.of(new LocalBinding("x", fieldType, valueType, TITLE, at(5))), div(text(derived("x", 5))), at(5))
                : div(text(TITLE));
        assertEquals(div(expected), inlined.viewOf("app.Home"));
    }

    @Test
    void mountOfAPlacedComponent_isKept_withTheValuesThatTheParentPassed() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Chart", 5, arg("points", TITLE))),
                withView("app.Chart", mounted(prop("points"))));

        assertEquals(div(mounted(TITLE)), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    private static ElementNode mounted(Expression argument) {
        var mount = new WidgetMount(new JsExport("acme/charts.js", "line"), List.of(argument), null, at(2));

        return new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), mount, List.of(), at(1));
    }

    private static ComponentUnit withProp(String name, PropField prop, Expression... children) {
        return new ComponentUnit(new ComponentBlueprint(name, name, "Half.java", false, null, null,
                List.of(), List.of(prop), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), div(children)));
    }

    @Test
    void localOfAPlacedComponent_staysInThePlaceOfTheComponent_andReadsTheArgument() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5, arg("label", TITLE))),
                withView("app.Badge", let(div(text(derived("upper", 9))), local("upper", prop("label")))));

        assertEquals(div(let(div(text(derived("upper", 9))), local("upper", TITLE))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void localWithANameOfTheReceivingView_getsTheFirstFreeNumber_andItsReadsGetTheNewName() {
        var inlined = inline("app.Home",
                withView("app.Home", let(div(ref("app.Badge", 5, arg("label", TITLE))), local("open", TASKS), local("open1", TASKS))),
                withView("app.Badge", let(div(text(derived("open", 9))), local("open", prop("label")))));

        assertEquals(let(div(let(div(text(derived("open2", 9))), local("open2", TITLE))), local("open", TASKS), local("open1", TASKS)),
                inlined.viewOf("app.Home"));
    }

    @Test
    void syntheticLocal_getsTheNextFreeNumber() {
        var inlined = inline("app.Home",
                withView("app.Home", let(div(ref("app.Badge", 5, arg("label", TITLE))), local("q$0", TASKS), local("q$1", TASKS))),
                withView("app.Badge", let(div(text(derived("q$0", 9))), local("q$0", prop("label")))));

        assertEquals(let(div(let(div(text(derived("q$2", 9))), local("q$2", TITLE))), local("q$0", TASKS), local("q$1", TASKS)),
                inlined.viewOf("app.Home"));
    }

    @Test
    void sameComponentUsedTwice_givesANewNameToTheLocalOfTheSecondPlace() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5, arg("label", TITLE)), ref("app.Badge", 6, arg("label", TASKS))),
                withView("app.Badge", let(div(text(derived("open", 9))), local("open", prop("label")))));

        assertEquals(div(
                let(div(text(derived("open", 9))), local("open", TITLE)),
                let(div(text(derived("open1", 9))), local("open1", TASKS))), inlined.viewOf("app.Home"));
    }

    @Test
    void localThatBecameAConstant_isPutInPlaceOfItsReads_andALetWithoutLocalsBecomesItsBody() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi")))),
                withView("app.Badge", let(div(text(derived("upper", 9))), local("upper", prop("label")))));

        assertEquals(div(div(text(lit("hi")))), inlined.viewOf("app.Home"));
    }

    @Test
    void localThatReadsAConstantLocal_readsItsValue() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi")))),
                withView("app.Badge", let(div(text(derived("both", 9))),
                        local("upper", prop("label")),
                        local("both", new BinaryExpression(derived("upper", 8), BinaryOperator.ADD, TITLE, at(8))))));

        assertEquals(div(let(div(text(derived("both", 9))),
                local("both", new BinaryExpression(lit("hi"), BinaryOperator.ADD, TITLE, at(8))))), inlined.viewOf("app.Home"));
    }

    @Test
    void localPassedToAPlacedChild_isReadByItsNewName() {
        var inlined = inline("app.A",
                withView("app.A", let(div(ref("app.B", 1, arg("label", TITLE))), local("open", TASKS))),
                withView("app.B", let(div(ref("app.C", 2, arg("value", derived("open", 7)))), local("open", prop("label")))),
                component("app.C", text(prop("value"))));

        assertEquals(let(div(let(div(div(text(derived("open1", 7)))), local("open1", TITLE))), local("open", TASKS)),
                inlined.viewOf("app.A"));
    }

    @Test
    void rowOfAPlacedComponent_whoseItemHasANameOfALocal_getsANewNameForTheItem_andTheArgumentReadsTheLocal() {
        var inlined = inline("app.Home",
                withView("app.Home", let(div(ref("app.Rows", 5, arg("extra", derived("item", 5)))), local("item", TITLE))),
                withView("app.Rows", row("item", text(new BinaryExpression(item("item", 9), BinaryOperator.ADD, prop("extra"), at(9))))));

        assertEquals(let(div(row("item1", text(new BinaryExpression(item("item1", 9), BinaryOperator.ADD, derived("item", 5), at(9))))),
                        local("item", TITLE)),
                inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void localOfAComponentPlacedInARow_whoseNameIsTheItemOfTheRow_getsANewName() {
        var inlined = inline("app.Home",
                withView("app.Home", row("t", ref("app.Badge", 5, arg("label", valueOf("t", 5))))),
                withView("app.Badge", let(div(text(derived("t", 9))), local("t", prop("label")))));

        assertEquals(row("t", let(div(text(derived("t1", 9))), local("t1", valueOf("t", 5)))), inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void rowInsideARowWithTheSameItemName_getsANewName_andTheArgumentReadsTheOuterItem() {
        var inlined = inline("app.Home",
                withView("app.Home", row("item", ref("app.Rows", 5, arg("extra", item("item", 5))))),
                withView("app.Rows", row("item", text(new BinaryExpression(item("item", 9), BinaryOperator.ADD, prop("extra"), at(9))))));

        assertEquals(row("item", row("item1", text(new BinaryExpression(item("item1", 9), BinaryOperator.ADD, item("item", 5), at(9))))),
                inlined.viewOf("app.Home"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void itemOfAWhereAndParameterOfAHandler_getANewName_theArgumentReadsTheOuterItem_andTheHandlerKeepsItsName() {
        var where = new ListQuery(TASKS, List.of(new ListStage.Where(parameter("t", 9),
                new BinaryExpression(parameter("t", 9), BinaryOperator.EQUAL, prop("extra"), at(9)))), at(9));
        var handler = new HandlerExpression("press", List.of(parameter("t", 8)),
                new BinaryExpression(parameter("t", 8), BinaryOperator.EQUAL, prop("extra"), at(8)), at(8));
        var inlined = inline("app.Home",
                withView("app.Home", row("t", ref("app.Badge", 5, arg("extra", item("t", 5))))),
                withView("app.Badge", div(text(new ListSize(where, at(9))), ref("app.Counter", 8, arg("onPress", handler)))),
                stateful("app.Counter", text(lit("x"))));

        var renamedWhere = new ListQuery(TASKS, List.of(new ListStage.Where(parameter("t1", 9),
                new BinaryExpression(parameter("t1", 9), BinaryOperator.EQUAL, item("t", 5), at(9)))), at(9));
        var renamedHandler = new HandlerExpression("press", List.of(parameter("t2", 8)),
                new BinaryExpression(parameter("t2", 8), BinaryOperator.EQUAL, item("t", 5), at(8)), at(8));
        assertEquals(row("t", div(text(new ListSize(renamedWhere, at(9))), ref("app.Counter", 8, arg("onPress", renamedHandler)))),
                inlined.viewOf("app.Home"));
    }

    @Test
    void itemOfASumAndOfARemoveIf_getANewName_andTheArgumentReadsTheOuterItem() {
        var sum = new ListSum(TASKS, parameter("t", 9),
                new BinaryExpression(parameter("t", 9), BinaryOperator.ADD, prop("extra"), at(9)), NumericType.INT, at(9));
        var remove = new ListRemoveIf(TASKS, new ListStage.Where(parameter("t", 8),
                new BinaryExpression(parameter("t", 8), BinaryOperator.EQUAL, prop("extra"), at(8))), at(8));
        var handler = new HandlerExpression("press", List.of(), remove, at(8));
        var inlined = inline("app.Home",
                withView("app.Home", row("t", ref("app.Badge", 5, arg("extra", item("t", 5))))),
                withView("app.Badge", div(text(sum), ref("app.Counter", 8, arg("onPress", handler)))),
                stateful("app.Counter", text(lit("x"))));

        var renamedSum = new ListSum(TASKS, parameter("t1", 9),
                new BinaryExpression(parameter("t1", 9), BinaryOperator.ADD, item("t", 5), at(9)), NumericType.INT, at(9));
        var renamedRemove = new ListRemoveIf(TASKS, new ListStage.Where(parameter("t2", 8),
                new BinaryExpression(parameter("t2", 8), BinaryOperator.EQUAL, item("t", 5), at(8))), at(8));
        assertEquals(row("t", div(text(renamedSum), ref("app.Counter", 8, arg("onPress", new HandlerExpression("press", List.of(), renamedRemove, at(8)))))),
                inlined.viewOf("app.Home"));
    }

    private static Argument place(String field, Expression owner) {
        return new Argument(TypeRef.declared("java.lang", "String"), TypeRef.declared("java.lang", "String"), owner, List.of(new Target.Bound(field)));
    }

    private static VariableExpression bound(String name, int line) {
        return new VariableExpression(name, VariableKind.BOUND, at(line));
    }

    private static EachNode row(String item, Expression body) {
        return new EachNode(TASKS, item(item, 1), TypeRef.declared("app", "Task"), body, new ListKey.Field("id"), at(1));
    }

    private static VariableExpression item(String name, int line) {
        return new VariableExpression(name, VariableKind.LOOP_ITEM, at(line));
    }

    private static RefRead valueOf(String item, int line) {
        return new RefRead(item(item, line), RefFacet.VALUE, at(line));
    }

    private static VariableExpression parameter(String name, int line) {
        return new VariableExpression(name, VariableKind.LOCAL, at(line));
    }

    private static LetExpression let(Expression body, LocalBinding... bindings) {
        return new LetExpression(List.of(bindings), body, at(1));
    }

    private static LocalBinding local(String name, Expression value) {
        return new LocalBinding(name, TypeRef.declared("java.lang", "String"), TypeRef.declared("java.lang", "String"), value, at(1));
    }

    private static VariableExpression derived(String name, int line) {
        return new VariableExpression(name, VariableKind.DERIVED, at(line));
    }

    private List<List<String>> args() {
        return diagnostics.problems().stream().map(Problem::args).toList();
    }

    private List<ErrorCode> codes() {
        return diagnostics.problems().stream().map(Problem::code).toList();
    }
}
