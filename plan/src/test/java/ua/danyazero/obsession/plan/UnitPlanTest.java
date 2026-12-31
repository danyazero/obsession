package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class UnitPlanTest {

    @Test
    void componentUnit_needsExactlyOneRoot() {
        assertThrows(IllegalArgumentException.class, () -> new UnitPlan("app.Home", UnitKind.COMPONENT, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(plain(), plain())));
    }

    @Test
    void slotUnit_isAFragment() {
        var unit = new UnitPlan("app.Home", UnitKind.SLOT, List.of(plain(), new StaticText(lit("x"))));

        assertEquals(2, unit.roots().size());
    }

    @Test
    void plainElement_cannotHoldADynamicAttribute() {
        var error = assertThrows(IllegalArgumentException.class, () -> new PlainElement("a", TagKind.NORMAL,
                List.of(attribute("title", state("title"))), List.of(), List.of()));

        assertTrue(error.getMessage().contains("title"));
    }

    @Test
    void boundElement_needsSomethingToBind() {
        assertThrows(IllegalArgumentException.class,
                () -> new BoundElement("div", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(), null));
    }

    @Test
    void elementThatSetsItsTextByBinding_cannotHaveChildren() {
        assertThrows(IllegalArgumentException.class, () -> new BoundElement("div", TagKind.NORMAL, new Address(0), List.of(attribute("id", lit("a"))), List.of(), List.of(), null, List.of(), null));
        assertThrows(IllegalArgumentException.class, () -> new BoundElement("div", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(plain()), state("count")));
    }

    @Test
    void nodes_doNotChangeAfterCreation() {
        var children = new ArrayList<PlanNode>(List.of(new SlotPlan("body", 0)));
        var div = new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), children);

        children.clear();

        assertEquals(1, div.children().size());
        assertThrows(UnsupportedOperationException.class, () -> div.children().clear());
    }

    private static PlainElement plain() {
        return new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of());
    }
}
