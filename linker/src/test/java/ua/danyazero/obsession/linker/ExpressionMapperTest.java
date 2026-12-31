package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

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
        var each = new EachNode(ONE, item, TypeRef.declared("app", "Task"), ONE, new ListKey.Field("id"), at(5));

        var mapped = assertInstanceOf(EachNode.class, ExpressionMapper.map(each, it -> it == ONE ? TWO : it));

        assertEquals(new EachNode(TWO, item, TypeRef.declared("app", "Task"), TWO, new ListKey.Field("id"), at(5)), mapped);
    }

    @Test
    void let_keepsItsNamesTypesAndPositions_andMapsTheInitializersAndTheBody() {
        var let = new LetExpression(List.of(new LocalBinding("open", new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.INT), ONE, at(2))), ONE, at(5));

        assertEquals(
                new LetExpression(List.of(new LocalBinding("open", new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.INT), TWO, at(2))), TWO, at(5)),
                ExpressionMapper.map(let, it -> it == ONE ? TWO : it));
    }

    @Test
    void refRead_keepsItsFacetAndPosition_andMapsItsRef() {
        var read = new RefRead(ONE, RefFacet.INDEX, at(5));

        assertEquals(new RefRead(TWO, RefFacet.INDEX, at(5)), ExpressionMapper.map(read, it -> it == ONE ? TWO : it));
    }

    @Test
    void nonNull_mapsItsValue() {
        assertEquals(new NonNull(TWO), ExpressionMapper.map(new NonNull(ONE), it -> it == ONE ? TWO : it));
    }

    @Test
    void arithmeticResult_keepsItsType_andMapsItsValue() {
        assertEquals(new ArithmeticResult(NumericType.INT, TWO), ExpressionMapper.map(new ArithmeticResult(NumericType.INT, ONE), it -> it == ONE ? TWO : it));
    }

    @Test
    void numericCast_keepsItsTypesAndPosition_andMapsItsValue() {
        var cast = new NumericCast(NumericType.DOUBLE, NumericType.INT, ONE, at(5));

        assertEquals(new NumericCast(NumericType.DOUBLE, NumericType.INT, TWO, at(5)), ExpressionMapper.map(cast, it -> it == ONE ? TWO : it));
    }

    @Test
    void standardCall_keepsItsFunctionAndPosition_andMapsItsArguments() {
        var call = new StandardCall(StandardFunction.STRING_CONTAINS, List.of(ONE, ONE), at(5));

        assertEquals(new StandardCall(StandardFunction.STRING_CONTAINS, List.of(TWO, TWO), at(5)), ExpressionMapper.map(call, it -> it == ONE ? TWO : it));
    }

    @Test
    void callOfAJavaScriptFunction_keepsItsFunctionAndPosition_andMapsItsArguments() {
        var function = new JsExport("acme/forms.js", "valid");
        Function<Expression, Expression> replace = it -> it == ONE ? TWO : it;

        assertEquals(new ClientCall(function, List.of(TWO, TWO), at(5)),
                ExpressionMapper.map(new ClientCall(function, List.of(ONE, TWO), at(5)), replace));
        assertEquals(new IsomorphicCall(function, "app.Forms", "isValid", List.of(TWO, TWO), at(5)),
                ExpressionMapper.map(new IsomorphicCall(function, "app.Forms", "isValid", List.of(ONE, TWO), at(5)), replace));
    }

    @Test
    void mountOfAWidget_keepsItsFunctionItsReferenceAndPosition_andMapsItsArguments() {
        var function = new JsExport("acme/charts.js", "line");

        assertEquals(new WidgetMount(function, List.of(TWO, TWO), "chart", at(5)),
                ExpressionMapper.map(new WidgetMount(function, List.of(ONE, TWO), "chart", at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void callOfAWidget_keepsItsMethodAndPosition_andMapsItsArguments() {
        var read = new WidgetRead("chart", at(5));

        assertEquals(new WidgetCall(read, "zoom", List.of(TWO), at(5)),
                ExpressionMapper.map(new WidgetCall(read, "zoom", List.of(ONE), at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void itemPlace_keepsItsPathAndPosition_andMapsItsRef() {
        var place = new ItemPlace(ONE, List.of("meta", "note"), at(5));

        assertEquals(new ItemPlace(TWO, List.of("meta", "note"), at(5)), ExpressionMapper.map(place, it -> it == ONE ? TWO : it));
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
        var value = new RecordValue(TypeRef.OBJECT, List.of(new FieldValue("data", ONE)), at(5));

        assertEquals(new RecordValue(TypeRef.OBJECT, List.of(new FieldValue("data", TWO)), at(5)),
                ExpressionMapper.map(value, it -> it == ONE ? TWO : it));
    }

    @Test
    void listSize_mapsItsList() {
        assertEquals(new ListSize(TWO, at(5)), ExpressionMapper.map(new ListSize(ONE, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listSnapshot_mapsItsList() {
        assertEquals(new ListSnapshot(TWO, at(5)), ExpressionMapper.map(new ListSnapshot(ONE, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listClear_mapsItsList() {
        assertEquals(new ListClear(TWO, at(5)), ExpressionMapper.map(new ListClear(ONE, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listRemoveIf_mapsItsListAndItsPredicate() {
        var item = new VariableExpression("t", VariableKind.LOCAL, at(1));

        assertEquals(new ListRemoveIf(TWO, new ListStage.Where(item, TWO), at(5)),
                ExpressionMapper.map(new ListRemoveIf(ONE, new ListStage.Where(item, ONE), at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listSum_mapsItsListAndItsValue_andKeepsItsItemAndType() {
        var item = new VariableExpression("t", VariableKind.LOCAL, at(1));

        assertEquals(new ListSum(TWO, item, TWO, NumericType.DOUBLE, at(5)),
                ExpressionMapper.map(new ListSum(ONE, item, ONE, NumericType.DOUBLE, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void listAdd_mapsItsListAndItsValue() {
        assertEquals(new ListAdd(TWO, TWO, ListEnd.LAST, at(5)), ExpressionMapper.map(new ListAdd(ONE, ONE, ListEnd.LAST, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void localDeclaration_keepsItsTypeAndAMissingValue_andMapsTheValue() {
        var saved = new VariableExpression("saved", VariableKind.LOCAL, at(1));

        assertEquals(new LocalDeclaration(saved, TWO, at(5)),
                ExpressionMapper.map(new LocalDeclaration(saved, ONE, at(5)), it -> it == ONE ? TWO : it));
        assertEquals(new LocalDeclaration(saved, null, at(5)),
                ExpressionMapper.map(new LocalDeclaration(saved, null, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void ifStatement_mapsEveryPart_andKeepsAMissingElse() {
        assertEquals(new IfStatement(TWO, TWO, TWO, at(5)),
                ExpressionMapper.map(new IfStatement(ONE, ONE, ONE, at(5)), it -> it == ONE ? TWO : it));
        assertEquals(new IfStatement(TWO, TWO, null, at(5)),
                ExpressionMapper.map(new IfStatement(ONE, ONE, null, at(5)), it -> it == ONE ? TWO : it));
    }

    @Test
    void tryStatement_keepsTheCaughtTypes_andMapsEveryBlock() {
        var e = new VariableExpression("e", VariableKind.LOCAL, at(1));
        var types = List.of("java.lang.Exception");
        var before = new BlockExpression(List.of(ONE), at(2));
        var after = new BlockExpression(List.of(TWO), at(2));
        var statement = new TryStatement(before, List.of(new CatchClause(types, e, before, at(3))), before, at(5));

        assertEquals(
                new TryStatement(after, List.of(new CatchClause(types, e, after, at(3))), after, at(5)),
                ExpressionMapper.map(statement, it -> it == before ? after : it));
    }

    @Test
    void serverRun_keepsItsPlaceInTheRequest_andMapsTheArgumentsAndTheTargets() {
        var saved = new VariableExpression("saved", VariableKind.LOCAL, at(1));
        var draft = new VariableExpression("draft", VariableKind.STATE, at(1));
        var run = new ServerRun("app.Notes", "add.2", 1, 2,
                List.of(new RunArgument("title", ONE)), List.of(new RunWrite("saved", saved)), true, at(5));

        assertEquals(
                new ServerRun("app.Notes", "add.2", 1, 2,
                        List.of(new RunArgument("title", TWO)), List.of(new RunWrite("saved", draft)), true, at(5)),
                ExpressionMapper.map(run, it -> it == ONE ? TWO : it == saved ? draft : it));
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
