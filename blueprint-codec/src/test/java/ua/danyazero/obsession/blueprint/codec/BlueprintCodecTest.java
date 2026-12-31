package ua.danyazero.obsession.blueprint.codec;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import static org.junit.jupiter.api.Assertions.*;

class BlueprintCodecTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("expressions")
    void everyNode_survivesRoundTrip(Expression node) {
        var unit = Samples.unitWith(node);

        assertEquals(unit, roundTrip(unit));
    }

    @Test
    void javaFloat_isWrittenWithItsOwnName() {
        var json = BlueprintCodec.dump(Samples.unitWith(new JavaFloat(Samples.ITEM)));

        assertTrue(json.contains("\"jflt\""), json);
    }

    @Test
    void samples_coverEveryExpressionType() {
        var covered = Samples.expressions().stream().map(Object::getClass).collect(Collectors.toSet());
        Set<Class<?>> expected = concreteTypesOf(Expression.class)
                .filter(type -> type != ErrorExpression.class)
                .collect(Collectors.toSet());

        assertEquals(expected, covered, "add a sample (and a tag in Mixins) for the new Expression type");
    }

    @Test
    void ruleScopes_surviveRoundTrip() {
        var decoded = roundTrip(Samples.counter());

        var componentUnit = assertInstanceOf(ComponentUnit.class, decoded);

        var scopes = componentUnit.blueprint().rules().stream().map(CssRule::scope).toList();
        assertEquals(List.of(RuleScope.PLAIN, new RuleScope.Pseudo(":hover", 1), new RuleScope.Grouped("CARD", "hover", 2)),
                scopes);
    }

    @Test
    void constructorBindings_surviveRoundTrip() {
        var decoded = assertInstanceOf(ComponentUnit.class, roundTrip(Samples.counter()));

        assertEquals(Samples.CONSTRUCTORS, decoded.blueprint().constructors());
    }

    @Test
    void queries_surviveRoundTrip_andAreWrittenWithTheirArgumentsDebounceAndCondition() {
        var decoded = assertInstanceOf(ComponentUnit.class, roundTrip(Samples.counter()));
        var json = good();

        assertEquals(Samples.QUERIES, decoded.blueprint().queries());
        assertTrue(json.contains("\"action\":\"found\",\"dependencies\":[\"app.TaskService\",\"java.time.Clock\"],\"arguments\":[{\"key\":\"count\",\"value\":{\"t\":\"var\""), json);
        assertTrue(json.contains("\"debounceMillis\":300,\"enabled\":{\"t\":\"bin\""), json);
        assertTrue(json.contains("\"action\":\"total\",\"dependencies\":[\"app.TaskService\"],\"arguments\":[],\"debounceMillis\":0,\"enabled\":null}"), json);
    }

    @Test
    void statusNode_isWrittenWithTheKindOfItsOwner() {
        var handler = BlueprintCodec.dump(Samples.unitWith(new ClearError(StatusOwner.handler("save"), Position.NONE)));
        var query = BlueprintCodec.dump(Samples.unitWith(new ClearError(StatusOwner.query("save"), Position.NONE)));

        assertTrue(handler.contains("\"view\":{\"t\":\"clear\",\"owner\":{\"kind\":\"HANDLER\",\"name\":\"save\"}"), handler);
        assertTrue(query.contains("\"view\":{\"t\":\"clear\",\"owner\":{\"kind\":\"QUERY\",\"name\":\"save\"}"), query);
    }

    @Test
    void queryNodes_areWrittenWithTheNameOfTheirQuery() {
        var data = BlueprintCodec.dump(Samples.unitWith(new QueryData("found", Position.NONE)));
        var refetch = BlueprintCodec.dump(Samples.unitWith(new QueryRefetch("found", Position.NONE)));

        assertTrue(data.contains("\"view\":{\"t\":\"qdata\",\"query\":\"found\""), data);
        assertTrue(refetch.contains("\"view\":{\"t\":\"refetch\",\"query\":\"found\""), refetch);
    }

    @Test
    void sharedConstant_isWrittenWithItsOwnerAndField() {
        var json = BlueprintCodec.dump(Samples.unitWith(new SharedConstant("app.Forms", "EMAIL", Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"const\",\"owner\":\"app.Forms\",\"field\":\"EMAIL\""), json);
    }

    @Test
    void callOfAJavaScriptFunction_isWrittenWithItsModule_andOnlyAnIsomorphicOneWithItsJavaMethod() {
        var function = new JsExport("acme-forms/validators.js", "valid");
        var client = BlueprintCodec.dump(Samples.unitWith(new ClientCall(function, List.of(), Position.NONE)));
        var isomorphic = BlueprintCodec.dump(Samples.unitWith(new IsomorphicCall(function, "app.Forms", "isValid", List.of(), Position.NONE)));

        assertTrue(client.contains("\"view\":{\"t\":\"client\",\"function\":{\"module\":\"acme-forms/validators.js\",\"name\":\"valid\"},\"arguments\":[]"), client);
        assertTrue(isomorphic.contains("\"view\":{\"t\":\"iso\",\"function\":{\"module\":\"acme-forms/validators.js\",\"name\":\"valid\"},"
                + "\"owner\":\"app.Forms\",\"method\":\"isValid\",\"arguments\":[]"), isomorphic);
    }

    @Test
    void mount_isWrittenInItsElement_withTheFunctionAndTheNameOfTheReference() {
        var mount = new WidgetMount(new JsExport("acme/charts.js", "line"), List.of(), "chart", Position.NONE);
        var element = new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), mount, List.of(), Position.NONE);

        var json = BlueprintCodec.dump(Samples.unitWith(element));

        assertTrue(json.contains("\"styles\":[],\"mount\":{\"t\":\"mount\",\"function\":{\"module\":\"acme/charts.js\",\"name\":\"line\"},"
                + "\"arguments\":[],\"widget\":\"chart\""), json);
    }

    @Test
    void callOfAWidget_isWrittenWithItsReceiver() {
        var json = BlueprintCodec.dump(Samples.unitWith(new WidgetCall(new WidgetRead("chart", Position.NONE), "imageUri", List.of(), Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"wcall\",\"widget\":{\"t\":\"widget\",\"widget\":\"chart\""), json);
        assertTrue(json.contains("\"method\":\"imageUri\",\"arguments\":[]"), json);
    }

    @Test
    void constructorTargets_areWrittenWithTheirKind() {
        var json = good();

        assertTrue(json.contains("{\"t\":\"prop\",\"field\":\"label\"}"), json);
        assertTrue(json.contains("{\"t\":\"seed\",\"field\":\"count\"}"), json);
        assertTrue(json.contains("{\"t\":\"bound\",\"field\":\"value\"}"), json);
    }

    @Test
    void pageParams_surviveRoundTrip_andAreWrittenWithTheKindOfTheirType() {
        var decoded = assertInstanceOf(ComponentUnit.class, roundTrip(Samples.counter()));
        var json = good();

        assertEquals(Samples.PAGE, decoded.blueprint().page());
        assertTrue(json.contains("{\"name\":\"tab\",\"source\":\"OPTIONAL_QUERY\",\"type\":{\"t\":\"enum\",\"qualifiedName\":\"app.Tab\"}}"), json);
    }

    @Test
    void nullStateInitializer_survivesRoundTrip() {
        var decoded = roundTrip(Samples.counter());
        
        var componentUnit = assertInstanceOf(ComponentUnit.class, decoded);
        assertEquals(null, componentUnit.blueprint().state().get(1).initializer());
    }

    @Test
    void positionNone_staysNoneAfterRoundTrip() {
        var unit = Samples.unitWith(new VariableExpression("x", VariableKind.LOCAL, Position.NONE));

        var decoded = roundTrip(unit);
        var componentUnit = assertInstanceOf(ComponentUnit.class, decoded);
        var view = componentUnit.blueprint().view();

        assertTrue(view.position().isNopos());
    }

    @ParameterizedTest
    @MethodSource("literals")
    void literal_keepsValueAndJavaType(Object value, LiteralKind kind) {
        var unit = Samples.literal(value, kind);

        assertEquals(unit, roundTrip(unit));
    }

    @Test
    void literal_isWrittenAsAsciiOnly() {
        var bytes = BlueprintCodec.encode(Samples.literal("Привіт 😀 \uD800", LiteralKind.STRING));

        for (byte b : bytes) assertTrue(b >= 0, "non-ASCII byte in the file");
    }

    @Test
    void slot_isWrittenWithItsName() {
        var unit = Samples.unitWith(new SlotExpression("content", Samples.AT));

        assertTrue(BlueprintCodec.dump(unit).contains("\"view\":{\"t\":\"slot\",\"name\":\"content\","));
    }

    @Test
    void each_isWrittenWithItsKeyFieldAndItsParts() {
        var json = BlueprintCodec.dump(Samples.unitWith(Samples.each()));

        assertTrue(json.contains("\"view\":{\"t\":\"each\",\"source\":{\"t\":\"var\",\"name\":\"tasks\""), json);
        assertTrue(json.contains("\"key\":{\"t\":\"field\",\"name\":\"id\"}"), json);
    }

    @Test
    void each_keyedByItsItem_isReadBackWithTheItemAsItsKey() {
        var each = Samples.each();
        var unit = Samples.unitWith(new EachNode(each.source(), each.item(), TypeRef.declared("java.lang", "String"), each.body(), ListKey.ITEM, each.position()));
        var back = (EachNode) ((ComponentUnit) roundTrip(unit)).blueprint().view();

        assertEquals(ListKey.ITEM, back.key());
        assertEquals(TypeRef.declared("java.lang", "String"), back.itemType());
    }

    @Test
    void encode_isDeterministic() {
        assertArrayEquals(BlueprintCodec.encode(Samples.counter()), BlueprintCodec.encode(Samples.counter()));
    }

    @Test
    void encode_endsWithNewline() {
        var text = new String(BlueprintCodec.encode(Samples.counter()), StandardCharsets.UTF_8);

        assertTrue(text.endsWith("}\n"));
    }

    @Test
    void arithmeticResult_isWrittenWithItsType() {
        var json = BlueprintCodec.dump(Samples.unitWith(new ArithmeticResult(NumericType.INT, Samples.ITEM)));

        assertTrue(json.contains("\"view\":{\"t\":\"arith\",\"type\":\"INT\",\"value\":{\"t\":\"var\",\"name\":\"task\""), json);
    }

    @Test
    void integralRemainder_isWrittenWithBothOperands() {
        var json = BlueprintCodec.dump(Samples.unitWith(new IntegralRemainder(Samples.ITEM, Samples.ITEM, Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"irem\",\"left\":{\"t\":\"var\",\"name\":\"task\""), json);
    }

    @Test
    void remainderOperator_isWrittenByItsName() {
        var json = BlueprintCodec.dump(Samples.unitWith(new BinaryExpression(Samples.ITEM, BinaryOperator.REMAINDER, Samples.ITEM, Position.NONE)));

        assertTrue(json.contains("\"kind\":\"REMAINDER\""), json);
    }

    @Test
    void eachTypeOfAFamily_hasItsOwnName() {
        for (var mixin : Mixins.class.getDeclaredClasses()) {
            var types = mixin.getAnnotation(com.fasterxml.jackson.annotation.JsonSubTypes.class);
            if (types == null) continue;

            var names = Arrays.stream(types.value()).map(com.fasterxml.jackson.annotation.JsonSubTypes.Type::name).toList();
            assertEquals(Set.copyOf(names).size(), names.size(), mixin.getSimpleName() + " " + names);
        }
    }

    @Test
    void listAdd_isWrittenWithTheEndOfTheList() {
        var json = BlueprintCodec.dump(Samples.unitWith(new ListAdd(Samples.ITEM, Samples.ITEM, ListEnd.FIRST, Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"add\",\"list\":{\"t\":\"var\",\"name\":\"task\""), json);
        assertTrue(json.contains("\"end\":\"FIRST\""), json);
    }

    @Test
    void listClear_isWrittenWithItsList() {
        var json = BlueprintCodec.dump(Samples.unitWith(new ListClear(Samples.ITEM, Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"lclear\",\"list\":{\"t\":\"var\",\"name\":\"task\""), json);
    }

    @Test
    void listRemoveIf_isWrittenWithItsPredicate() {
        var item = new VariableExpression("t", VariableKind.LOCAL, Position.NONE);
        var json = BlueprintCodec.dump(Samples.unitWith(new ListRemoveIf(Samples.ITEM, new ListStage.Where(item, item), Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"rmif\",\"list\":{\"t\":\"var\",\"name\":\"task\""), json);
        assertTrue(json.contains("\"where\":{"), json);
    }

    @Test
    void listSum_isWrittenWithItsItemValueAndType() {
        var item = new VariableExpression("t", VariableKind.LOCAL, Position.NONE);
        var json = BlueprintCodec.dump(Samples.unitWith(new ListSum(Samples.ITEM, item, item, NumericType.DOUBLE, Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"sum\",\"list\":{\"t\":\"var\",\"name\":\"task\""), json);
        assertTrue(json.contains("\"type\":\"DOUBLE\""), json);
    }

    @Test
    void numericCast_isWrittenWithBothTypes() {
        var json = BlueprintCodec.dump(Samples.unitWith(new NumericCast(NumericType.DOUBLE, NumericType.INT, Samples.ITEM, Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"cast\",\"from\":\"DOUBLE\",\"to\":\"INT\",\"value\":{\"t\":\"var\",\"name\":\"task\""), json);
    }

    @Test
    void encode_producesTheDocumentedFormat() {
        var position = Samples.AT;
        var unit = new ComponentUnit(new ComponentBlueprint("app.Hello", "Hello", "Hello.java", false, null, null,
                List.of(), List.of(), List.of(), List.of(new Loader("load", List.of("app.TaskService"))), List.of(),
                List.of(new CssRule("c1", RuleScope.PLAIN, "color", "red", 1)),
                List.of(new SharedConstant("app.Forms", "EMAIL", position)),
                List.of(new JsExport("acme/forms.js", "valid")),
                List.of("chart"),
                new TextNode(new LiteralExpression("hi", LiteralKind.STRING, position), position)));

        var expected = """
                {"format":57,"version":"%s","unit":{"t":"component","blueprint":{\
                "qualifiedName":"app.Hello","simpleName":"Hello","sourceFile":"Hello.java","isReactive":false,"page":null,\
                "head":null,"state":[],"props":[],"constructors":[],"loaders":[{"name":"load","dependencies":["app.TaskService"]}],"queries":[],\
                "rules":[{"className":"c1","scope":{"t":"plain"},"property":"color","value":"red","coverage":1}],\
                "constants":[{"t":"const","owner":"app.Forms","field":"EMAIL","position":{"line":3,"column":7}}],\
                "functions":[{"module":"acme/forms.js","name":"valid"}],\
                "widgets":["chart"],\
                "view":{"t":"text","value":{"t":"lit","value":"hi","kind":"STRING","position":{"line":3,"column":7}},\
                "position":{"line":3,"column":7}}}}}
                """.formatted(Framework.VERSION);

        assertEquals(expected, BlueprintCodec.dump(unit));
    }

    @Test
    void headOfAPage_survivesRoundTrip() {
        var was = Samples.counter().blueprint();
        var head = new HeadNode(List.of(Samples.element()), Samples.AT);
        var unit = new ComponentUnit(new ComponentBlueprint(was.qualifiedName(), was.simpleName(), was.sourceFile(),
                was.isReactive(), was.page(), head, was.state(), was.props(), was.constructors(), was.loaders(), was.queries(), was.rules(), was.constants(), was.functions(), was.widgets(),
                was.view()));

        assertEquals(unit, roundTrip(unit));
    }

    @Test
    void headUnit_isWrittenWithItsTypeAndSurvivesRoundTrip() {
        var unit = new HeadUnit(new HeadBlueprint("app.OpenGraph", "OpenGraph", "OpenGraph.java",
                List.of(), Samples.CONSTRUCTORS, new HeadNode(List.of(Samples.element()), Samples.AT)));

        assertTrue(BlueprintCodec.dump(unit).contains("\"unit\":{\"t\":\"head\","));
        assertEquals(unit, roundTrip(unit));
    }

    @Test
    void delegatedFlag_isWrittenAndSurvivesRoundTrip() {
        var handler = new HandlerExpression(null, List.of(), new LiteralExpression("x", LiteralKind.STRING, Samples.AT), Samples.AT);
        var delegated = new EventAttribute("onclick", "click", true, handler, Samples.AT);
        var direct = new EventAttribute("onfocus", "focus", false, handler, Samples.AT);

        assertTrue(BlueprintCodec.dump(Samples.unitWith(delegated)).contains("\"jsName\":\"click\",\"delegated\":true,"));
        assertTrue(BlueprintCodec.dump(Samples.unitWith(direct)).contains("\"jsName\":\"focus\",\"delegated\":false,"));
        assertEquals(Samples.unitWith(direct), roundTrip(Samples.unitWith(direct)));
    }

    @Test
    void dump_isTheFileContent() {
        var unit = Samples.counter();

        assertEquals(new String(BlueprintCodec.encode(unit), StandardCharsets.UTF_8), BlueprintCodec.dump(unit));
    }

    @Test
    void encode_refusesErrorExpression() {
        var unit = Samples.unitWith(Expression.ERROR);

        var thrown = assertThrows(IllegalStateException.class, () -> BlueprintCodec.encode(unit));
        assertTrue(thrown.getMessage().contains("ErrorExpression"));
    }

    @Test
    void encode_refusesErrorExpressionNestedDeep() {
        var unit = Samples.unitWith(new TextNode(Expression.ERROR, Samples.AT));

        assertThrows(IllegalStateException.class, () -> BlueprintCodec.encode(unit));
    }

    @Test
    void decode_rejectsUnknownNodeTag() {
        assertRejected(good().replace("\"t\":\"el\"", "\"t\":\"zzz\""));
    }

    @Test
    void decode_rejectsUnknownTargetKind() {
        assertRejected(good().replace("\"t\":\"seed\"", "\"t\":\"zzz\""));
    }

    @Test
    void decode_rejectsConstructorThatDoesNotBindEveryParameter() {
        assertRejected(good().replace("[\"java.lang.String\",\"int\"]", "[\"java.lang.String\"]"));
    }

    @Test
    void decode_rejectsUnknownUnitKind() {
        assertRejected(good().replace("\"t\":\"component\"", "\"t\":\"widget\""));
    }

    @Test
    void decode_rejectsOtherFormat_andNamesTheBuilder() {
        var json = good().replace("\"format\":" + BlueprintCodec.FORMAT, "\"format\":99");

        var thrown = assertThrows(BlueprintFormatException.class,
                () -> BlueprintCodec.decode(json.getBytes(StandardCharsets.UTF_8)));
        assertTrue(thrown.getMessage().contains("rebuild"), thrown.getMessage());
    }

    @Test
    void decode_rejectsUnknownField() {
        assertRejected(good().replace("\"simpleName\"", "\"shortName\""));
    }

    @Test
    void decode_rejectsExtraField() {
        assertRejected(good().replace("\"simpleName\":", "\"extra\":1,\"simpleName\":"));
    }

    @Test
    void decode_rejectsMissingField() {
        assertRejected(good().replace("\"simpleName\":\"Counter\",", ""));
    }

    @Test
    void decode_rejectsUnknownEnumName() {
        assertRejected(good().replace("\"kind\":\"NORMAL\"", "\"kind\":\"WEIRD\""));
    }

    @Test
    void decode_rejectsEnumAsNumber() {
        assertRejected(good().replace("\"kind\":\"NORMAL\"", "\"kind\":0"));
    }

    @Test
    void decode_rejectsWrongFieldType() {
        assertRejected(good().replace("\"line\":3", "\"line\":\"x\""));
    }

    @Test
    void decode_rejectsLiteralThatDoesNotMatchItsKind() {
        var json = new String(BlueprintCodec.encode(Samples.literal(1, LiteralKind.INT)), StandardCharsets.UTF_8);

        assertRejected(json.replace("\"value\":1", "\"value\":\"abc\""));
    }

    @Test
    void decode_rejectsTrailingData() {
        assertRejected(good() + "{}");
    }

    @Test
    void decode_rejectsNullUnit() {
        assertRejected("{\"format\":1,\"framework\":\"x\",\"unit\":null}");
    }

    @Test
    void decode_rejectsEmptyAndGarbage() {
        assertRejected("");
        assertRejected("hello");
        assertRejected("[]");
    }

    @Test
    void decode_everyTruncationIsAFormatError() {
        var bytes = BlueprintCodec.encode(Samples.counter());

        for (int length = 0; length < bytes.length - 1; length++) {
            var cut = Arrays.copyOf(bytes, length);
            assertThrows(BlueprintFormatException.class, () -> BlueprintCodec.decode(cut), "length " + length);
        }
    }
   
    @Test
    void deepTree_roundTrips() {
        var unit = Samples.nested(400);

        assertEquals(unit, roundTrip(unit));
    }

    @Test
    void tooDeepTree_isAFormatErrorNotAStackOverflow() {
        var bytes = assertDoesNotThrow(() -> BlueprintCodec.encode(Samples.nested(900)));

        assertInstanceOf(Unit.class, BlueprintCodec.decode(bytes));
        var tooDeep = new String(bytes, StandardCharsets.UTF_8)
                .replace("\"view\":", "\"view\":" + "{\"t\":\"par\",\"expression\":".repeat(1100));
        assertRejected(tooDeep);
    }

    @Test
    void fingerprint_ignoresPositions() {
        assertEquals(
                BlueprintCodec.fingerprint(named("x", new Position(1, 1))),
                BlueprintCodec.fingerprint(named("x", new Position(40, 9))));
    }

    @Test
    void fingerprint_changesWhenTheContentChanges() {
        assertNotEquals(
                BlueprintCodec.fingerprint(named("x", Samples.AT)),
                BlueprintCodec.fingerprint(named("y", Samples.AT)));
    }

    @Test
    void fingerprint_isSixtyFourHexDigits() {
        assertTrue(BlueprintCodec.fingerprint(Samples.counter()).matches("[0-9a-f]{64}"));
    }

    @Test
    void fingerprint_refusesErrorExpression() {
        assertThrows(IllegalStateException.class,
                () -> BlueprintCodec.fingerprint(Samples.unitWith(Expression.ERROR)));
    }

    @Test
    void positions_stillGoToTheFile() {
        var before = BlueprintCodec.dump(named("x", new Position(1, 1)));
        var after = BlueprintCodec.dump(named("x", new Position(40, 9)));

        assertTrue(before.contains("\"line\":1"), before);
        assertTrue(after.contains("\"line\":40"), after);
    }

    @Test
    void standardCall_isWrittenWithItsFunctionAndItsArguments() {
        var call = new StandardCall(StandardFunction.STRING_STARTS_WITH, List.of(Samples.ITEM, Samples.ONE), Position.NONE);
        var json = BlueprintCodec.dump(Samples.unitWith(call));

        assertTrue(json.contains("\"view\":{\"t\":\"std\",\"function\":\"STRING_STARTS_WITH\",\"arguments\":[{\"t\":\"var\",\"name\":\"task\""), json);
    }

    @Test
    void itemPlace_isWrittenWithItsRefAndItsPath() {
        var json = BlueprintCodec.dump(Samples.unitWith(new ItemPlace(Samples.ITEM, List.of("meta", "note"), Position.NONE)));

        assertTrue(json.contains("\"view\":{\"t\":\"place\",\"ref\":{\"t\":\"var\",\"name\":\"task\""), json);
        assertTrue(json.contains("\"path\":[\"meta\",\"note\"]"), json);
    }

    @Test
    void refRead_isWrittenWithItsRefAndItsFacet() {
        var json = BlueprintCodec.dump(Samples.unitWith(Samples.refRead(RefFacet.INDEX)));

        assertTrue(json.contains("\"view\":{\"t\":\"read\",\"ref\":{\"t\":\"var\",\"name\":\"task\""), json);
        assertTrue(json.contains("\"facet\":\"INDEX\""), json);
    }

    @Test
    void patchAction_isWrittenWithItsKindAndItsChanges() {
        var action = RefAction.patch(Samples.ITEM, List.of(new FieldValue("data", Samples.ONE)), Samples.AT);
        var json = BlueprintCodec.dump(Samples.unitWith(action));

        assertTrue(json.contains("\"view\":{\"t\":\"action\",\"ref\":{\"t\":\"var\",\"name\":\"task\""), json);
        assertTrue(json.contains("\"kind\":\"PATCH\",\"changes\":[{\"field\":\"data\",\"value\":{\"t\":\"lit\""), json);
    }

    @Test
    void removeAction_staysWithoutChangesAndValue() {
        var unit = Samples.unitWith(RefAction.remove(Samples.ITEM, Samples.AT));
        var back = (RefAction) ((ComponentUnit) roundTrip(unit)).blueprint().view();

        assertTrue(back.changes().isEmpty());
        assertNull(back.value());
    }

    @Test
    void listQuery_isWrittenWithItsRootAndItsStagesInOrder() {
        var json = BlueprintCodec.dump(Samples.unitWith(Samples.listQuery()));

        assertTrue(json.contains("\"view\":{\"t\":\"query\",\"root\":{\"t\":\"var\",\"name\":\"tasks\""), json);
        assertTrue(json.contains("\"stages\":[{\"t\":\"where\",\"item\":{\"t\":\"var\",\"name\":\"t\""), json);
        assertTrue(json.contains("{\"t\":\"sort\",\"field\":\"data\"},{\"t\":\"reverse\"}]"), json);
    }

    private static Unit roundTrip(Unit unit) {
        return BlueprintCodec.decode(BlueprintCodec.encode(unit));
    }

    private static Stream<Class<?>> concreteTypesOf(Class<?> type) {
        if (!type.isSealed()) return Stream.of(type);

        return Arrays.stream(type.getPermittedSubclasses()).flatMap(BlueprintCodecTest::concreteTypesOf);
    }
    
    static Stream<Expression> expressions() {
        return Samples.expressions().stream();
    }

    private static String good() {
        return new String(BlueprintCodec.encode(Samples.counter()), StandardCharsets.UTF_8);
    }

    private static void assertRejected(String json) {
        assertThrows(BlueprintFormatException.class, () -> BlueprintCodec.decode(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static Unit named(String name, Position at) {
        return Samples.unitWith(new VariableExpression(name, VariableKind.LOCAL, at));
    }

    static Stream<Arguments> literals() {
        return Stream.of(
                Arguments.of(null, LiteralKind.NULL),
                Arguments.of(true, LiteralKind.BOOLEAN),
                Arguments.of(Integer.MIN_VALUE, LiteralKind.INT),
                Arguments.of((short) 3, LiteralKind.INT),
                Arguments.of(5L, LiteralKind.LONG),
                Arguments.of(9007199254740993L, LiteralKind.LONG),
                Arguments.of(0.1, LiteralKind.DOUBLE),
                Arguments.of(0.1f, LiteralKind.DOUBLE),
                Arguments.of(1e300, LiteralKind.DOUBLE),
                Arguments.of(0.1f, LiteralKind.FLOAT),
                Arguments.of(Float.NaN, LiteralKind.FLOAT),
                Arguments.of(Double.NaN, LiteralKind.DOUBLE),
                Arguments.of(Double.POSITIVE_INFINITY, LiteralKind.DOUBLE),
                Arguments.of("\uD800 lone \u0000 \"q\" </script> 😀 Привіт", LiteralKind.STRING));
    }
	
}