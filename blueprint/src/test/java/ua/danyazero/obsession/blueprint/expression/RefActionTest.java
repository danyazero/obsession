package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class RefActionTest {

    private static final VariableExpression ITEM = new VariableExpression("task", VariableKind.LOOP_ITEM, Position.NONE);
    private static final VariableExpression DRAFT = new VariableExpression("draft", VariableKind.STATE, Position.NONE);
    private static final Expression DONE = new LiteralExpression("done", LiteralKind.STRING, Position.NONE);
    private static final List<FieldValue> CHANGES = List.of(new FieldValue("data", DRAFT));

    @Test
    void factories_buildEachKindOfAction() {
        assertEquals(RefActionKind.PATCH, RefAction.patch(ITEM, CHANGES, Position.NONE).kind());
        assertEquals(RefActionKind.REPLACE, RefAction.replace(ITEM, DONE, Position.NONE).kind());
        assertEquals(RefActionKind.REMOVE, RefAction.remove(ITEM, Position.NONE).kind());
    }

    @Test
    void actionThatDoesNotFitItsKind_isRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new RefAction(ITEM, RefActionKind.PATCH, List.of(), null, Position.NONE));
        assertThrows(IllegalArgumentException.class,
                () -> new RefAction(ITEM, RefActionKind.PATCH, CHANGES, DONE, Position.NONE));
        assertThrows(IllegalArgumentException.class,
                () -> new RefAction(ITEM, RefActionKind.REPLACE, List.of(), null, Position.NONE));
        assertThrows(IllegalArgumentException.class,
                () -> new RefAction(ITEM, RefActionKind.REMOVE, CHANGES, null, Position.NONE));
    }

    @Test
    void action_isNotAReactiveRead_evenWhenItsValueReadsState() {
        assertFalse(RefAction.patch(ITEM, CHANGES, Position.NONE).isReactive());
        assertFalse(RefAction.replace(ITEM, DRAFT, Position.NONE).isReactive());
    }

    @Test
    void recordPatch_dependsOnItsBaseAndOnTheValuesOfItsChanges() {
        var patch = new RecordPatch(new RefRead(ITEM, RefFacet.VALUE, Position.NONE), CHANGES, Position.NONE);

        assertEquals(Set.of("item:task#value", "state:draft"), patch.reactiveRefs());
    }

    @Test
    void recordPatch_withoutChanges_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RecordPatch(ITEM, List.of(), Position.NONE));
    }
}
