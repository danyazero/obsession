package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class ListQueryTest {

    private static final VariableExpression TASKS = new VariableExpression("tasks", VariableKind.STATE, Position.NONE);
    private static final VariableExpression FILTER = new VariableExpression("filter", VariableKind.STATE, Position.NONE);
    private static final VariableExpression PLAIN = new VariableExpression("plain", VariableKind.FIELD, Position.NONE);
    private static final VariableExpression ITEM = new VariableExpression("t", VariableKind.LOCAL, Position.NONE);
    private static final ListStage SORTED = new ListStage.SortedBy("data");

    @Test
    void query_dependsOnItsRootAndOnWhatItsPredicatesRead() {
        var query = new ListQuery(TASKS, List.of(new ListStage.Where(ITEM, FILTER), SORTED), Position.NONE);

        assertEquals(Set.of("state:tasks", "state:filter"), query.reactiveRefs());
    }

    @Test
    void queryOfAPlainList_thatReadsNoState_isNotReactive() {
        var query = new ListQuery(PLAIN, List.of(new ListStage.Where(ITEM, ITEM), ListStage.REVERSED), Position.NONE);

        assertFalse(query.isReactive());
    }

    @Test
    void queryOfAQuery_isOneQueryOfTheSameRoot() {
        var sorted = new ListQuery(TASKS, List.of(SORTED), Position.NONE);
        var reversed = new ListQuery(sorted, List.of(ListStage.REVERSED), Position.NONE);

        assertSame(TASKS, reversed.root());
        assertEquals(List.of(SORTED, ListStage.REVERSED), reversed.stages());
    }

    @Test
    void queryWithoutStages_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ListQuery(TASKS, List.of(), Position.NONE));
    }
}
