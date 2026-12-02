package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class EachNodeTest {

    private static final VariableExpression TASKS = new VariableExpression("tasks", VariableKind.STATE, Position.NONE);
    private static final VariableExpression ITEM = new VariableExpression("task", VariableKind.LOOP_ITEM, Position.NONE);
    private static final VariableExpression TITLE = new VariableExpression("title", VariableKind.STATE, Position.NONE);
    private static final VariableExpression PLAIN = new VariableExpression("plain", VariableKind.FIELD, Position.NONE);

    @Test
    void reactiveRefs_areTheOnesOfTheSourceTheBodyAndTheEmptyView() {
        var node = new EachNode(TASKS, ITEM, "app.Task", div(new TextNode(ITEM, Position.NONE)), new ListKey.Field("id"),
                div(new TextNode(TITLE, Position.NONE)), Position.NONE);

        assertEquals(Set.of("state:tasks", "state:title"), node.reactiveRefs());
    }

    @Test
    void theItemItself_isNotAReactiveRef() {
        var node = new EachNode(PLAIN, ITEM, "app.Task", div(new TextNode(ITEM, Position.NONE)), new ListKey.Field("id"), null, Position.NONE);

        assertTrue(node.reactiveRefs().isEmpty());
        assertFalse(node.isReactive());
    }

    @Test
    void hasEmpty_tellsWhetherThereIsAnEmptyView() {
        assertFalse(new EachNode(TASKS, ITEM, "app.Task", div(PLAIN), new ListKey.Field("id"), null, Position.NONE).hasEmpty());
        assertTrue(new EachNode(TASKS, ITEM, "app.Task", div(PLAIN), new ListKey.Field("id"), div(PLAIN), Position.NONE).hasEmpty());
    }

    @Test
    void itemReads_areTheFacetsOfTheItemThatTheRowReads() {
        var row = div(new TextNode(new RefRead(ITEM, RefFacet.INDEX, Position.NONE), Position.NONE));
        var node = new EachNode(TASKS, ITEM, "app.Task", row, new ListKey.Field("id"), div(new TextNode(TITLE, Position.NONE)), Position.NONE);

        assertEquals(Set.of("position"), node.itemReads());
    }

    @Test
    void itemReads_areEmpty_whenTheRowReadsOnlyOtherValues() {
        var node = new EachNode(TASKS, ITEM, "app.Task", div(new TextNode(TITLE, Position.NONE)), new ListKey.Field("id"), null, Position.NONE);

        assertTrue(node.itemReads().isEmpty());
    }

    private static ElementNode div(Expression child) {
        return ElementNode.builder("div", TagKind.NORMAL, Position.NONE).addChild(child).build();
    }
}
