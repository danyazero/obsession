package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class PlanBuilderTest {

    @Test
    void staticView_keepsItsOrderAndHasNoBoundElements() {
        var unit = plan(div(text(lit("a")), div(text(lit("b")))));

        assertEquals(UnitKind.COMPONENT, unit.kind());
        assertEquals("app.Home", unit.owner());
        var root = assertInstanceOf(PlainElement.class, unit.roots().getFirst());
        assertEquals("div", root.tag());
        assertEquals(2, root.children().size());
        assertEquals(lit("a"), assertInstanceOf(StaticText.class, root.children().getFirst()).value());
        assertInstanceOf(PlainElement.class, root.children().get(1));
    }

    @Test
    void constantAttributesAndStyles_stayInTheElement() {
        var view = element("a", List.of(attribute("href", lit("/"))), List.of(), List.of());

        var element = assertInstanceOf(PlainElement.class, plan(view).roots().getFirst());

        assertEquals("href", element.attributes().getFirst().htmlName());
    }

    @Test
    void slot_becomesAPlaceForTheContent() {
        var unit = plan(div(new SlotExpression("body", AT)));

        assertEquals(new SlotPlan("body"), root(unit).children().getFirst());
    }

    @Test
    void childComponent_receivesItsViewsAsContentOfTheCaller() {
        var unit = plan(div(reference("app.Panel", content("body", div(text(lit("hi")))))));

        var panel = component(root(unit), 0);
        assertEquals("app.Panel", panel.qualifiedName());

        var body = panel.contents().getFirst();
        assertEquals("body", body.slot());
        var slot = unitOf(body);
        assertEquals(UnitKind.SLOT, slot.kind());
        assertEquals("app.Home", slot.owner());
        assertEquals("div", root(slot).tag());
    }

    @Test
    void dataProps_areNotContent() {
        var unit = plan(div(reference("app.Badge", content("count", lit("1")))));

        assertTrue(component(root(unit), 0).contents().isEmpty());
    }

    @Test
    void contentOfContent_isOwnedByTheSameCaller() {
        var inner = div(reference("app.Card", content("body", text(lit("x")))));
        var unit = plan(div(reference("app.Panel", content("body", inner))));

        var panel = component(root(unit), 0);
        var card = component(root(unitOf(panel.contents().getFirst())), 0);

        assertEquals("app.Home", unitOf(card.contents().getFirst()).owner());
    }

    @Test
    void unsupportedExpression_isNamedInTheError() {
        var error = assertThrows(IllegalArgumentException.class, () -> plan(div(Expression.ERROR)));

        assertTrue(error.getMessage().contains("app.Home"));
        assertTrue(error.getMessage().contains("ErrorExpression"));
    }

    @Test
    void buildingTwice_givesTheSamePlan() {
        var view = div(clickable("a"), dynamic(), reference("app.Panel", content("body", div(clickable("b")))));

        assertEquals(plan(view), plan(view));
    }


}
