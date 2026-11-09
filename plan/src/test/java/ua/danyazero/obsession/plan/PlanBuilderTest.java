package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.PlanNode.NONE;

public class PlanBuilderTest {
    private static final Position AT = new Position(1, 1);

    @Test
    void elementsAndTexts_keepTheirOrderAndAreNotNumbered() {
        var unit = PlanBuilder.componentPlan("app.Home", div(text("a"), div(text("b"))));

        assertEquals(UnitKind.COMPONENT, unit.kind());
        assertEquals("app.Home", unit.owner());
        var root = assertInstanceOf(ElementPlan.class, unit.roots().getFirst());
        assertEquals("div", root.tag());
        assertEquals(NONE, root.address());
        assertEquals(2, root.children().size());
        var first = assertInstanceOf(TextPlan.class, root.children().getFirst());
        assertTrue(first.isStatic());
        assertEquals(NONE, first.id());
        assertInstanceOf(ElementPlan.class, root.children().get(1));
    }

    @Test
    void slot_becomesAPlaceForTheContent() {
        var unit = PlanBuilder.componentPlan("app.Panel", div(new SlotExpression("body", AT)));

        var root = assertInstanceOf(ElementPlan.class, unit.roots().getFirst());
        assertEquals(new SlotPlan("body"), root.children().getFirst());
    }

    @Test
    void childComponent_receivesItsViewsAsContentOfTheCaller() {
        var content = div(text("hi"));
        var unit = PlanBuilder.componentPlan("app.Home",
                div(reference("app.Panel", new FieldValue("body", content))));

        var root = assertInstanceOf(ElementPlan.class, unit.roots().getFirst());
        var panel = assertInstanceOf(ComponentPlan.class, root.children().getFirst());
        assertEquals("app.Panel", panel.qualifiedName());
        assertEquals(NONE, panel.id());

        var body = panel.contents().getFirst();
        assertEquals("body", body.slot());
        assertEquals(UnitKind.SLOT, body.unit().kind());
        assertEquals("app.Home", body.unit().owner());
        assertEquals("div", assertInstanceOf(ElementPlan.class, body.unit().roots().getFirst()).tag());
    }

    @Test
    void dataProps_areNotContent() {
        var unit = PlanBuilder.componentPlan("app.Home",
                div(reference("app.Badge", new FieldValue("count", lit("1")))));

        var root = assertInstanceOf(ElementPlan.class, unit.roots().getFirst());
        assertTrue(assertInstanceOf(ComponentPlan.class, root.children().getFirst()).contents().isEmpty());
    }

    @Test
    void contentOfContent_isOwnedByTheSameCaller() {
        var inner = div(reference("app.Card", new FieldValue("body", text("x"))));
        var unit = PlanBuilder.componentPlan("app.Home",
                div(reference("app.Panel", new FieldValue("body", inner))));

        var root = assertInstanceOf(ElementPlan.class, unit.roots().getFirst());
        var panel = assertInstanceOf(ComponentPlan.class, root.children().getFirst());
        var content = assertInstanceOf(ElementPlan.class, panel.contents().getFirst().unit().roots().getFirst());
        var card = assertInstanceOf(ComponentPlan.class, content.children().getFirst());
        assertEquals("app.Home", card.contents().getFirst().unit().owner());
    }

    @Test
    void unsupportedExpression_isNamedInTheError() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> PlanBuilder.componentPlan("app.Home", div(Expression.ERROR)));

        assertTrue(error.getMessage().contains("app.Home"));
        assertTrue(error.getMessage().contains("ErrorExpression"));
    }

    private static LiteralExpression lit(String text) {
        return new LiteralExpression(text, LiteralKind.STRING, AT);
    }

    private static TextNode text(String value) {
        return new TextNode(lit(value), AT);
    }

    private static ElementNode div(Expression... children) {
        return new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), List.of(children), AT);
    }

    private static ComponentReference reference(String name, FieldValue... props) {
        return new ComponentReference(name, List.of(props), List.of(), AT);
    }
}
