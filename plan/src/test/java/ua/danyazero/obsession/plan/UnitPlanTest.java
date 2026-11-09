package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.PlanNode.NONE;

public class UnitPlanTest {


    @Test
    void elementWithoutAddress_isNotBound() {
        assertFalse(element(NONE).isBound());
        assertTrue(element(0).isBound());
    }

    @Test
    void componentUnit_needsExactlyOneRoot() {
        assertThrows(IllegalArgumentException.class, () -> new UnitPlan("app.Home", UnitKind.COMPONENT, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(element(NONE), element(NONE))));
    }

    @Test
    void slotUnit_isAFragment() {
        var unit = new UnitPlan("app.Home", UnitKind.SLOT, List.of(element(0), new TextPlan(null, NONE)));

        assertEquals(2, unit.roots().size());
    }

    @Test
    void nodes_doNotChangeAfterCreation() {
        var children = new ArrayList<PlanNode>(List.of(new SlotPlan("body")));
        var div = new ElementPlan("div", TagKind.NORMAL, NONE, List.of(), List.of(), List.of(), children);

        children.clear();

        assertEquals(1, div.children().size());
        assertThrows(UnsupportedOperationException.class, () -> div.children().clear());
    }

    private static ElementPlan element(int address) {
        return new ElementPlan("div", TagKind.NORMAL, address, List.of(), List.of(), List.of(), List.of());
    }
}
