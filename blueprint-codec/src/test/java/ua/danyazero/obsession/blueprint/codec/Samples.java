package ua.danyazero.obsession.blueprint.codec;

import java.util.List;

import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.blueprint.type.WildcardBound;

final class Samples {

    static final Position AT = new Position(3, 7);

    static final Expression ONE = new LiteralExpression(1, LiteralKind.INT, AT);
    static final Expression COUNT = new VariableExpression(
            "count",
            VariableKind.STATE,
            AT
    );

    static final PageConfig PAGE = new PageConfig("/", "Counter", "uk", List.of(
            new PageParam("label", PageParam.Source.PATH, new ParamType.StringType()),
            new PageParam("count", PageParam.Source.QUERY, new ParamType.IntType()),
            new PageParam("total", PageParam.Source.QUERY, new ParamType.LongType()),
            new PageParam("done", PageParam.Source.OPTIONAL_QUERY, new ParamType.BooleanType()),
            new PageParam("tab", PageParam.Source.OPTIONAL_QUERY, new ParamType.EnumType("app.Tab"))));

    static final List<ConstructorBinding> CONSTRUCTORS = List.of(
            new ConstructorBinding(
                    List.of("java.lang.String", "java.lang.Runnable", "int", "java.lang.String"),
                    List.of(
                            ParameterBinding.of(new Target.Prop("label")),
                            ParameterBinding.of(new Target.Prop("onDone")),
                            ParameterBinding.of(new Target.StateSeed("count")),
                            ParameterBinding.of(new Target.Bound("value"))
                    )
            ),
            new ConstructorBinding(
                    List.of("java.lang.String", "int"),
                    List.of(ParameterBinding.of(new Target.Prop("label")), ParameterBinding.UNBOUND)
            )
    );

    static final List<QueryField> QUERIES = List.of(
            new QueryField("found", TypeRef.declared("java.util", "List", TypeRef.declared("app", "Task")), "found", List.of("app.TaskService", "java.time.Clock"),
                    List.of(new RunArgument("count", COUNT)), 300, new BinaryExpression(COUNT, BinaryOperator.GREATER, ONE, AT)),
            new QueryField("total", TypeRef.declared("java.lang", "Integer"), "total", List.of("app.TaskService"), List.of(), 0, null)
    );

    private static final HandlerExpression HANDLER = new HandlerExpression(
            "increment",
            TypeRef.declared("app", "Save", TypeRef.declared("app", "Notes")),
            List.of(new VariableExpression("e", VariableKind.EVENT, AT)),
            new BlockExpression(
                    List.of(
                            new AssignmentExpression(
                                    COUNT,
                                    new BinaryExpression(COUNT, BinaryOperator.ADD, ONE, AT),
                                    AT
                            )
                    ),
                    AT
            ),
            AT
    );
    private static final Attribute ATTRIBUTE = new Attribute(
            "class",
            "className",
            new LiteralExpression("a", LiteralKind.STRING, AT),
            AttributeKind.CLASS,
            AT
    );
    private static final EventAttribute EVENT = new EventAttribute(
            "onclick",
            "onclick",
            true,
            HANDLER,
            AT
    );
    static final Expression ITEM = new VariableExpression("task", VariableKind.LOOP_ITEM, AT);
    private static final StyleVariable STYLE = new StyleVariable("--gap", ONE);
    private static final WidgetMount MOUNT = new WidgetMount(new JsExport("acme-charts/charts.js", "line"), List.of(COUNT, HANDLER), "chart", AT);
    private static final TextNode TEXT = new TextNode(COUNT, AT);

    private Samples() {
    }

    static List<Expression> expressions() {
        return List.of(
                new BinaryExpression(COUNT, BinaryOperator.ADD, ONE, AT),
                new TruncatingDivide(COUNT, ONE, AT),
                new IntegralRemainder(COUNT, ONE, AT),
                new BinaryExpression(COUNT, BinaryOperator.REMAINDER, ONE, AT),
                new JavaDouble(ONE),
                new JavaFloat(ONE),
                new NonNull(COUNT),
                new NumericCast(NumericType.DOUBLE, NumericType.INT, COUNT, AT),
                new ArithmeticResult(NumericType.INT, COUNT),
                new LiteralExpression("s", LiteralKind.STRING, AT),
                COUNT,
                new AssignmentExpression(COUNT, ONE, AT),
                new ConditionExpression(COUNT, ONE, ONE, AT),
                new ParenthesisExpression(ONE),
                new UnaryExpression(UnaryOperator.NEGATE, ONE, AT),
                new MemberExpression("name", COUNT, AT),
                new EnumConstantExpression("app.Theme", "DARK", AT),
                ATTRIBUTE,
                EVENT,
                STYLE,
                element(),
                TEXT,
                new HeadNode(List.of(element(), new SlotExpression("og", AT)), AT),
                HANDLER,
                new BlockExpression(List.of(ONE), AT),
                new ComponentReference(
                        "app.Row",
                        List.of(
                                new Argument(TypeRef.declared("java.lang", "String"), TypeRef.declared("java.lang", "String"), ONE, List.of(new Target.Prop("label"))),
                                new Argument(new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.INT), COUNT, List.of(new Target.StateSeed("seed"), new Target.Prop("start"))),
                                new Argument(TypeRef.declared("java.lang", "String"), new TypeRef.Null(), ONE, List.of()),
                                new Argument(TypeRef.declared("java.lang", "String"), TypeRef.declared("java.lang", "String"), new VariableExpression("value", VariableKind.BOUND, AT), List.of(new Target.Bound("text")))
                        ),
                        AT
                ),
                new SlotExpression("content", AT),
                each(),
                new LetExpression(
                        List.of(new LocalBinding("open", TypeRef.reactiveList(TypeRef.declared("app", "Task")), TypeRef.reactiveList(TypeRef.declared("app", "Task")), listQuery(), AT)),
                        new TextNode(new VariableExpression("open", VariableKind.DERIVED, AT), AT),
                        AT
                ),
                refRead(RefFacet.VALUE),
                new ItemPlace(ITEM, List.of("meta", "note"), AT),
                new StandardCall(StandardFunction.STRING_CONTAINS, List.of(COUNT, ONE), AT),
                RefAction.patch(ITEM, List.of(new FieldValue("data", ONE)), AT),
                RefAction.replace(ITEM, recordPatch(), AT),
                RefAction.remove(ITEM, AT),
                recordPatch(),
                listQuery(),
                new ListSize(listQuery(), AT),
                new ListSnapshot(listQuery(), AT),
                new RecordValue(TypeRef.OBJECT, List.of(new FieldValue("data", ONE)), AT),
                new ListValue(List.of(ONE), AT),
                new ListAdd(new VariableExpression("tasks", VariableKind.STATE, AT), ONE, ListEnd.LAST, AT),
                new ListAdd(new VariableExpression("tasks", VariableKind.STATE, AT), ONE, ListEnd.FIRST, AT),
                new ListClear(new VariableExpression("tasks", VariableKind.STATE, AT), AT),
                new ListRemoveIf(new VariableExpression("tasks", VariableKind.STATE, AT), done(), AT),
                new ListSum(new VariableExpression("tasks", VariableKind.STATE, AT), ITEM_OF_SUM, new MemberExpression("qty", ITEM_OF_SUM, AT), NumericType.INT, AT),
                new CallbackCall(new VariableExpression("onPress", VariableKind.PROP, AT), List.of(ONE), AT),
                new ComponentMethodCall("total", new FunctionBody(List.of(), new BlockExpression(List.of(new ReturnStatement(ONE, AT)), AT), AT), List.of(ONE), AT),
                new FunctionCall("app.Format", "money", true, new FunctionBody(List.of(new VariableExpression("sum", VariableKind.LOCAL, AT)), new BlockExpression(List.of(new ReturnStatement(ONE, AT)), AT), AT), List.of(ONE), AT),
                new CallbackReference(new VariableExpression("onPress", VariableKind.PROP, AT), "accept", AT),
                new LocalDeclaration(new VariableExpression("saved", VariableKind.LOCAL, AT), null, AT),
                new IfStatement(COUNT, new BlockExpression(List.of(new ReturnStatement(AT)), AT), ONE, AT),
                new ReturnStatement(AT),
                new ReturnStatement(ONE, AT),
                new TryStatement(
                        new BlockExpression(List.of(ONE), AT),
                        List.of(new CatchClause(
                                List.of("app.ValidationException", "java.io.IOException"),
                                new VariableExpression("e", VariableKind.LOCAL, AT),
                                new BlockExpression(List.of(ONE), AT),
                                AT)),
                        new BlockExpression(List.of(ONE), AT),
                        AT),
                new ServerRun(
                        "app.Notes", "add.2", 0, 1,
                        List.of(new RunArgument("title", COUNT)),
                        List.of(new RunWrite("saved", new VariableExpression("saved", VariableKind.LOCAL, AT))),
                        false,
                        AT),
                new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, AT),
                new FailedWith(StatusOwner.handler("save"), "app.Notes$Invalid", AT),
                new DetailsOf(StatusOwner.handler("save"), "app.Notes$Invalid", TypeRef.declared("java.util", "List", TypeRef.declared("java.lang", "String")), AT),
                new ClearError(StatusOwner.handler("save"), AT),
                new StatusRead(StatusOwner.query("found"), StatusFacet.PENDING, AT),
                new QueryData("found", AT),
                new QueryRefetch("found", AT),
                new SharedConstant("app.Forms", "EMAIL", AT),
                new ClientCall(new JsExport("acme-charts/charts.js", "draw"), List.of(COUNT, ONE), AT),
                new IsomorphicCall(new JsExport("acme-forms/validators.js", "valid"), "app.Forms", "isValid", List.of(COUNT), AT),
                MOUNT,
                new WidgetRead("chart", AT),
                new WidgetCall(new NonNull(new WidgetRead("chart", AT)), "zoom", List.of(COUNT, ONE), AT)
        );
    }

    private static final VariableExpression ITEM_OF_SUM = new VariableExpression("t", VariableKind.LOCAL, AT);

    private static ListStage.Where done() {
        var item = new VariableExpression("t", VariableKind.LOCAL, AT);

        return new ListStage.Where(item, new MemberExpression("done", item, AT));
    }

    static ListQuery listQuery() {
        var item = new VariableExpression("t", VariableKind.LOCAL, AT);
        var stages = List.of(
                new ListStage.Where(item, new MemberExpression("done", item, AT)),
                new ListStage.SortedBy("data"),
                ListStage.REVERSED
        );

        return new ListQuery(new VariableExpression("tasks", VariableKind.STATE, AT), stages, AT);
    }

    static RefRead refRead(RefFacet facet) {
        return new RefRead(ITEM, facet, AT);
    }

    static RecordPatch recordPatch() {
        return new RecordPatch(refRead(RefFacet.VALUE), List.of(new FieldValue("data", ONE)), AT);
    }

    static EachNode each() {
        return new EachNode(
                new VariableExpression("tasks", VariableKind.STATE, AT),
                new VariableExpression("task", VariableKind.LOOP_ITEM, AT),
                TypeRef.declared("app", "Task"),
                element(),
                new ListKey.Field("id"),
                AT
        );
    }

    static ElementNode element() {
        return new ElementNode(
                "div",
                TagKind.NORMAL,
                List.of(ATTRIBUTE),
                List.of(EVENT),
                List.of(STYLE),
                MOUNT,
                List.of(TEXT),
                AT
        );
    }

    static ComponentUnit unitWith(Expression view) {
        return new ComponentUnit(new ComponentBlueprint("app.Counter", "Counter", "Counter.java", true, PAGE, null,
                List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), ONE), new StateField("later", new TypeRef.Primitive(PrimitiveKind.INT), null)),
                List.of(new PropField("label", TypeRef.declared("java.lang", "String"), false, new LiteralExpression("none", LiteralKind.STRING, AT)), new PropField("names", new TypeRef.Array(TypeRef.declared("java.lang", "String")), false, null), new PropField("onDone", TypeRef.declared("java.util.function", "Consumer", new TypeRef.Wildcard(WildcardBound.SUPER, TypeRef.declared("app", "Task"))), true, null)),
                CONSTRUCTORS,
                List.of(new Loader("load", List.of("app.TaskService", "app.Clock"))),
                QUERIES,
                List.of(new CssRule("c1", RuleScope.PLAIN, "color", "red", 1),
                        new CssRule("c2", new RuleScope.Pseudo(":hover", 1), "color", "blue", 1),
                        new CssRule("c3", new RuleScope.Grouped("CARD", "hover", 2), "color", "green", 1)),
                List.of(new SharedConstant("app.Forms", "EMAIL", AT)),
                List.of(new JsExport("acme/forms.js", "valid")),
                List.of("chart"),
                view));
    }

    static ComponentUnit counter() {
        return unitWith(element());
    }

    static ComponentUnit literal(Object value, LiteralKind kind) {
        return unitWith(new LiteralExpression(value, kind, Position.NONE));
    }

    static ComponentUnit nested(int depth) {
        Expression view = ONE;
        for (int i = 0; i < depth; i++) view = new ParenthesisExpression(view);
        return unitWith(view);
    }
}
