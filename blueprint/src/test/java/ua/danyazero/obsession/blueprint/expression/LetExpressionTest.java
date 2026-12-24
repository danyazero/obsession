package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class LetExpressionTest {

    private static final VariableExpression TASKS = new VariableExpression("tasks", VariableKind.STATE, Position.NONE);
    private static final VariableExpression TITLE = new VariableExpression("title", VariableKind.STATE, Position.NONE);
    private static final VariableExpression OPEN = derived("open");
    private static final VariableExpression COUNT = derived("count");

    @Test
    void readOfALocalVariable_isALocalRef() {
        assertEquals(Set.of("local:open"), OPEN.reactiveRefs());
    }

    @Test
    void reactiveRefs_putTheRefsOfTheInitializerInPlaceOfTheRead() {
        var let = let(List.of(binding("open", TASKS)), text(OPEN));

        assertEquals(Set.of("state:tasks"), let.reactiveRefs());
    }

    @Test
    void reactiveRefs_followAVariableThatReadsAVariableAboveIt() {
        var let = let(List.of(binding("open", TASKS), binding("count", new ListSize(OPEN, Position.NONE))), text(COUNT));

        assertEquals(Set.of("state:tasks"), let.reactiveRefs());
    }

    @Test
    void reactiveRefs_doNotHaveTheRefsOfAVariableThatTheBodyDoesNotRead() {
        var let = let(List.of(binding("open", TASKS)), text(TITLE));

        assertEquals(Set.of("state:title"), let.reactiveRefs());
    }

    @Test
    void reactiveRefs_keepALocalRefOfAnOuterLet() {
        var let = let(List.of(binding("count", new ListSize(OPEN, Position.NONE))), text(COUNT));

        assertEquals(Set.of("local:open"), let.reactiveRefs());
    }

    @Test
    void itemReads_ofARow_haveTheFacetsThatTheInitializersRead() {
        var item = new VariableExpression("task", VariableKind.LOOP_ITEM, Position.NONE);
        var row = let(List.of(binding("open", new RefRead(item, RefFacet.VALUE, Position.NONE))), text(OPEN));
        var each = new EachNode(TASKS, item, TypeRef.declared("app", "Task"), row, new ListKey.Field("id"), Position.NONE);

        assertEquals(Set.of("value"), each.itemReads());
        assertEquals(Set.of("state:tasks"), each.reactiveRefs());
    }

    @Test
    void letWithoutBindings_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> let(List.of(), text(TITLE)));
    }

    private static VariableExpression derived(String name) {
        return new VariableExpression(name, VariableKind.DERIVED, Position.NONE);
    }

    private static LocalBinding binding(String name, Expression value) {
        return new LocalBinding(name, TypeRef.OBJECT, TypeRef.OBJECT, value, Position.NONE);
    }

    private static LetExpression let(List<LocalBinding> bindings, Expression body) {
        return new LetExpression(bindings, body, Position.NONE);
    }

    private static Expression text(Expression value) {
        return new TextNode(value, Position.NONE);
    }
}
