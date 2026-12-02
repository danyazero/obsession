package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class RefReadTest {

    private static final VariableExpression TASKS = new VariableExpression("tasks", VariableKind.STATE, Position.NONE);
    private static final VariableExpression ITEM = new VariableExpression("task", VariableKind.LOOP_ITEM, Position.NONE);
    private static final VariableExpression PROP = new VariableExpression("task", VariableKind.REACTIVE_PROP, Position.NONE);
    private static final VariableExpression PLAIN = new VariableExpression("plain", VariableKind.FIELD, Position.NONE);

    @Test
    void readOfALoopItem_dependsOnTheFacetOfTheItem() {
        assertEquals(Set.of("item:task#value"), read(ITEM, RefFacet.VALUE).reactiveRefs());
        assertEquals(Set.of("item:task#pending"), read(ITEM, RefFacet.PENDING).reactiveRefs());
        assertEquals(Set.of("item:task#error"), read(ITEM, RefFacet.ERROR).reactiveRefs());
    }

    @Test
    void readOfAProp_dependsOnTheFacetOfTheProp() {
        assertEquals(Set.of("prop:task#value"), read(PROP, RefFacet.VALUE).reactiveRefs());
    }

    @Test
    void indexFirstAndLast_dependOnThePosition() {
        for (var facet : new RefFacet[]{RefFacet.INDEX, RefFacet.FIRST, RefFacet.LAST}) {
            assertEquals(Set.of("item:task#position"), read(ITEM, facet).reactiveRefs());
        }
    }

    @Test
    void readOfAValueThatIsNotReactive_isNotReactive() {
        assertFalse(read(PLAIN, RefFacet.VALUE).isReactive());
    }

    @Test
    void memberOfARead_keepsTheDependency() {
        var data = new MemberExpression("data", read(ITEM, RefFacet.VALUE), Position.NONE);

        assertEquals(Set.of("item:task#value"), data.reactiveRefs());
    }

    @Test
    void list_doesNotDependOnTheReadsOfItsOwnItem() {
        var row = div(new TextNode(read(ITEM, RefFacet.VALUE), Position.NONE));
        var list = new EachNode(TASKS, ITEM, "app.Task", row, new ListKey.Field("id"), null, Position.NONE);

        assertTrue(row.isReactive());
        assertEquals(Set.of("state:tasks"), list.reactiveRefs());
    }

    @Test
    void list_keepsTheReadsOfTheItemOfAnOuterList() {
        var outer = new VariableExpression("group", VariableKind.LOOP_ITEM, Position.NONE);
        var row = div(new TextNode(read(outer, RefFacet.VALUE), Position.NONE));
        var inner = new EachNode(PLAIN, ITEM, "app.Task", row, new ListKey.Field("id"), null, Position.NONE);

        assertEquals(Set.of("item:group#value"), inner.reactiveRefs());
    }

    private static RefRead read(Expression  ref, RefFacet facet) {
        return new RefRead(ref, facet, Position.NONE);
    }

    private static ElementNode div(Expression child) {
        return ElementNode.builder("div", TagKind.NORMAL, Position.NONE).addChild(child).build();
    }
}
