package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class InlineStageTest {

    @Test
    void componentWithoutState_isPlacedIntoItsParent() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5)),
                component("app.Badge", text(lit("new"))));

        assertEquals(div(div(text(lit("new")))), inlined.viewOf("app.Home"));
        assertFalse(inlined.hasErrors());
    }

    @Test
    void sameComponentUsedTwice_isPlacedTwice() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5), ref("app.Badge", 6)),
                component("app.Badge", text(lit("new"))));

        assertEquals(div(div(text(lit("new"))), div(text(lit("new")))), inlined.viewOf("app.Home"));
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
    }

    @Test
    void placedComponents_arePlacedInsideEachOther() {
        var inlined = inline("app.A",
                component("app.A", ref("app.B", 1)),
                component("app.B", ref("app.C", 1)),
                component("app.C", text(lit("deep"))));

        assertEquals(div(div(div(text(lit("deep"))))), inlined.viewOf("app.A"));
    }

    @Test
    void propRead_isReplacedEveryTime() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Pair", 5, arg("x", lit("v")))),
                component("app.Pair", text(prop("x")), text(prop("x"))));

        assertEquals(div(div(text(lit("v")), text(lit("v")))), inlined.viewOf("app.Home"));
    }

    @Test
    void propRead_becomesTheValueTheParentPassed() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi")))),
                component("app.Badge", text(prop("label"))));

        assertEquals(div(div(text(lit("hi")))), inlined.viewOf("app.Home"));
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
    }

    @Test
    void propPassedOn_isReplacedAtEveryLevel() {
        var inlined = inline("app.A",
                component("app.A", ref("app.B", 1, arg("x", lit("v")))),
                component("app.B", ref("app.C", 1, arg("y", prop("x")))),
                component("app.C", text(prop("y"))));

        assertEquals(div(div(div(text(lit("v"))))), inlined.viewOf("app.A"));
    }

    @Test
    void propsOfTheRoot_stayAsTheyAre() {
        var inlined = inline("app.Page", component("app.Page", text(prop("title"))));

        assertEquals(div(text(prop("title"))), inlined.viewOf("app.Page"));
        assertFalse(inlined.hasErrors());
    }

    @Test
    void propWithoutAValue_isReported_atBothPlaces() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 5)),
                component("app.Badge", text(prop("label"))));

        var problem = inlined.problems().getFirst();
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
        assertEquals(List.of(arg("start", lit("1"))), reference.props());

        assertEquals(div(div(text(lit("b")))), inlined.viewOf("app.Counter"));
    }

    @Test
    void valueOfABoundaryProp_isSubstitutedWhenTheParentIsPlaced() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Card", 1, arg("title", lit("t")))),
                component("app.Card", ref("app.Counter", 2, arg("start", prop("title")))),
                stateful("app.Counter"));

        var reference = (ComponentReference) ((ElementNode) ((ElementNode) inlined.viewOf("app.Home")).children().getFirst())
                .children().getFirst();
        assertEquals(List.of(arg("start", lit("t"))), reference.props());
    }

    @Test
    void views_areTheRootAndTheBoundariesOnly() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.Badge", 1), ref("app.Counter", 2)),
                component("app.Badge"),
                stateful("app.Counter"));

        assertEquals(List.of("app.Home", "app.Counter"), List.copyOf(inlined.views().keySet()));
    }

    @Test
    void rootWithState_isItsOwnBoundary() {
        var inlined = inline("app.Page",
                stateful("app.Page", ref("app.Badge", 1)),
                component("app.Badge", text(lit("b"))));

        assertEquals(List.of("app.Page"), List.copyOf(inlined.views().keySet()));
        assertEquals(div(div(text(lit("b")))), inlined.viewOf("app.Page"));
    }

    @Test
    void componentWithStateThatContainsItself_isNotACycle() {
        var inlined = inline("app.Tree", stateful("app.Tree", ref("app.Tree", 3)));

        assertFalse(inlined.hasErrors());
        var element = assertInstanceOf(ElementNode.class, inlined.viewOf("app.Tree"));
        assertFalse(element.children().isEmpty());
        assertInstanceOf(ComponentReference.class, element.children().getFirst());
    }

    @Test
    void cycleWithoutState_isReportedWithThePath_andDoesNotLoop() {
        var inlined = inline("app.A",
                component("app.A", ref("app.B", 5)),
                component("app.B", ref("app.A", 6)));

        assertEquals(1, inlined.problems().size());
        var problem = inlined.problems().getFirst();
        assertEquals(ErrorCode.LINK_COMPONENT_CYCLE, problem.code());
        assertEquals(List.of("app.A", "app.A -> app.B -> app.A"), problem.args());
        assertEquals(List.of(new Frame("app.B", "B.java", at(6)), new Frame("app.A", "A.java", at(5))), problem.trail());
    }

    @Test
    void componentThatContainsItself_withoutState_isReported() {
        var inlined = inline("app.Tree", component("app.Tree", ref("app.Tree", 3)));

        assertEquals(List.of("app.Tree", "app.Tree -> app.Tree"), inlined.problems().getFirst().args());
    }

    @Test
    void cycleAfterAnEntryPath_showsOnlyTheCycle() {
        var inlined = inline("app.Home",
                component("app.Home", ref("app.A", 1)),
                component("app.A", ref("app.B", 1)),
                component("app.B", ref("app.A", 1)));

        assertEquals("app.A -> app.B -> app.A", inlined.problems().getFirst().args().get(1));
    }

    @Test
    void unitMissingFromTheClosure_staysAReference_withoutAnotherProblem() {
        var inlined = inline("app.Home", component("app.Home", ref("app.Gone", 1)));

        assertFalse(inlined.hasErrors());
        var element = assertInstanceOf(ElementNode.class, inlined.viewOf("app.Home"));
        assertFalse(element.children().isEmpty());
        assertInstanceOf(ComponentReference.class, element.children().getFirst());
    }

    @Test
    void deepView_doesNotOverflowTheStack() {
        Expression chain = prop("x");
        for (int i = 0; i < 1500; i++) chain = new BinaryExpression(chain, BinaryOperator.ADD, lit("1"), at(1));

        var inlined = inline("app.Home",
                component("app.Home", ref("app.Long", 1, arg("x", lit("0")))),
                withView("app.Long", chain));

        var element = assertInstanceOf(ElementNode.class, inlined.viewOf("app.Home"));
        assertFalse(element.children().isEmpty());
        Expression node = element.children().getFirst();
        while (node instanceof BinaryExpression binary) node = binary.left();
        assertEquals(lit("0"), node);
    }

    private static Inlined inline(String root, Unit... units) {
        return InlineStage.of(root, ClosureStage.of(root, source(units)));
    }
}
