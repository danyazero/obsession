package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

import static org.junit.jupiter.api.Assertions.*;

public class LocalPlanTest {

    private static final LiteralExpression NULL = new LiteralExpression(null, LiteralKind.NULL, Position.NONE);

    @Test
    void localOfAReactiveList_isAList_withOrWithoutTheTypeOfItsItems() {
        assertTrue(new LocalPlan("open", "ua.danyazero.obsession.api.list.ReactiveList<app.Task>", NULL).isList());
        assertTrue(new LocalPlan("open", "ua.danyazero.obsession.api.list.ReactiveList", NULL).isList());
    }

    @Test
    void localOfAnotherType_isNotAList() {
        assertFalse(new LocalPlan("tasks", "java.util.List<app.Task>", NULL).isList());
        assertFalse(new LocalPlan("count", "long", NULL).isList());
    }
}
