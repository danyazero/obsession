package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.at;

public class ExpressionMapperTest {

    private static final Expression ONE = new LiteralExpression(1, LiteralKind.INT, at(1));
    private static final Expression TWO = new LiteralExpression(2, LiteralKind.INT, at(1));

    @Test
    void event_keepsItsNamesAndFlag_whenTheHandlerIsReplaced() {
        var delegated = new EventAttribute("onclick", "click", true, ONE, at(1));
        var direct = new EventAttribute("onfocus", "focus", false, ONE, at(1));

        var mappedDelegated = (EventAttribute) ExpressionMapper.map(delegated, it -> it == ONE ? TWO : it);
        var mappedDirect = (EventAttribute) ExpressionMapper.map(direct, it -> it == ONE ? TWO : it);

        assertEquals(TWO, mappedDelegated.handler());
        assertEquals("click", mappedDelegated.jsName());
        assertTrue(mappedDelegated.delegated());
        assertEquals(TWO, mappedDirect.handler());
        assertFalse(mappedDirect.delegated());
    }

    @Test
    void each_keepsItsKeyFieldAndPosition_andMapsEveryPart() {
        var item = new VariableExpression("task", VariableKind.LOOP_ITEM, at(1));
        var each = new EachNode(ONE, item, "app.Task", ONE, new ListKey.Field("id"), ONE, at(5));

        var mapped = assertInstanceOf(EachNode.class, ExpressionMapper.map(each, it -> it == ONE ? TWO : it));

        assertEquals(new EachNode(TWO, item, "app.Task", TWO, new ListKey.Field("id"), TWO, at(5)), mapped);
    }

    @Test
    void each_withoutAnEmptyView_staysWithout() {
        var item = new VariableExpression("task", VariableKind.LOOP_ITEM, at(1));
        var each = new EachNode(ONE, item, "app.Task", ONE, new ListKey.Field("id"), null, at(5));

        var mapped = assertInstanceOf(EachNode.class, ExpressionMapper.map(each, it -> it == ONE ? TWO : it));

        assertNull(mapped.empty());
    }

    @Test
    void refRead_keepsItsFacetAndPosition_andMapsItsRef() {
        var read = new RefRead(ONE, RefFacet.PENDING, at(5));

        assertEquals(new RefRead(TWO, RefFacet.PENDING, at(5)), ExpressionMapper.map(read, it -> it == ONE ? TWO : it));
    }

    @Test
    void refAction_keepsItsKind_andMapsItsRefItsChangesAndItsValue() {
        Function<Expression, Expression> replace = it -> it == ONE ? TWO : it;
        var patch = RefAction.patch(ONE, List.of(new FieldValue("data", ONE)), at(5));

        assertEquals(RefAction.patch(TWO, List.of(new FieldValue("data", TWO)), at(5)), ExpressionMapper.map(patch, replace));
        assertEquals(RefAction.replace(TWO, TWO, at(5)), ExpressionMapper.map(RefAction.replace(ONE, ONE, at(5)), replace));
        assertEquals(RefAction.remove(TWO, at(5)), ExpressionMapper.map(RefAction.remove(ONE, at(5)), replace));
    }

    @Test
    void recordPatch_mapsItsBaseAndItsChanges() {
        var patch = new RecordPatch(ONE, List.of(new FieldValue("data", ONE)), at(5));

        assertEquals(new RecordPatch(TWO, List.of(new FieldValue("data", TWO)), at(5)),
                ExpressionMapper.map(patch, it -> it == ONE ? TWO : it));
    }

    @Test
    void listQuery_mapsItsRootAndItsPredicates_andKeepsTheOtherStages() {
        var item = new VariableExpression("t", VariableKind.LOCAL, at(1));
        var query = new ListQuery(ONE, List.of(new ListStage.Where(item, ONE), new ListStage.SortedBy("data"), ListStage.REVERSED), at(5));

        assertEquals(
                new ListQuery(TWO, List.of(new ListStage.Where(item, TWO), new ListStage.SortedBy("data"), ListStage.REVERSED), at(5)),
                ExpressionMapper.map(query, it -> it == ONE ? TWO : it));
    }

    @Test
    void listQuery_whoseRootBecomesAQuery_continuesThatQuery() {
        var sorted = new ListQuery(ONE, List.of(new ListStage.SortedBy("data")), at(1));
        var reversed = new ListQuery(TWO, List.of(ListStage.REVERSED), at(5));

        assertEquals(
                new ListQuery(ONE, List.of(new ListStage.SortedBy("data"), ListStage.REVERSED), at(5)),
                ExpressionMapper.map(reversed, it -> it == TWO ? sorted : it));
    }

    @Test
    void recordValue_mapsTheValuesOfItsFields() {
        var value = new RecordValue("app.Task", List.of(new FieldValue("data", ONE)), at(5));

        assertEquals(new RecordValue("app.Task", List.of(new FieldValue("data", TWO)), at(5)),
                ExpressionMapper.map(value, it -> it == ONE ? TWO : it));
    }

    @Test
    void listSize_mapsItsList() {
        assertEquals(new ListSize(TWO, at(5)), ExpressionMapper.map(new ListSize(ONE, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listAdd_mapsItsListAndItsValue() {
        assertEquals(new ListAdd(TWO, TWO, at(5)), ExpressionMapper.map(new ListAdd(ONE, ONE, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listReload_mapsItsList() {
        assertEquals(new ListReload(TWO, at(5)), ExpressionMapper.map(new ListReload(ONE, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void callbackCall_mapsItsCallbackAndItsArguments() {
        assertEquals(new CallbackCall(TWO, List.of(TWO, TWO), at(5)),
                ExpressionMapper.map(new CallbackCall(ONE, List.of(ONE, TWO), at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listValue_mapsEachItem() {
        var value = new ListValue(List.of(ONE, ONE), at(5));

        assertEquals(new ListValue(List.of(TWO, TWO), at(5)), ExpressionMapper.map(value, it -> it == ONE ? TWO : it));
    }
}
