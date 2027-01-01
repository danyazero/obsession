package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.generator.FieldAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.generator.names.ClassName;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JavaExpressionsTest {

    private static final Position AT = Position.NONE;

    private final JavaWriter java = new JavaWriter(ClassName.renderer("app.Home"));
    private final JavaExpressions expressions = new JavaExpressions(java, FieldAccess.DIRECT);

    static List<Arguments> printArguments = List.of(
            argumentSet("state", variable("count", VariableKind.STATE), "self.count"),
            argumentSet("prop", variable("title", VariableKind.PROP), "self.title"),
            argumentSet("reactive prop", variable("title", VariableKind.REACTIVE_PROP), "self.title"),
            argumentSet("bound field", variable("value", VariableKind.BOUND), "self.value"),
            argumentSet("field", variable("limit", VariableKind.FIELD), "self.limit"),
            argumentSet("local", variable("total", VariableKind.LOCAL), "total$"),
            argumentSet("loop item", variable("task", VariableKind.LOOP_ITEM), "task$"),

            argumentSet("null", literal(null, LiteralKind.NULL), "null"),
            argumentSet("boolean", literal(true, LiteralKind.BOOLEAN), "true"),
            argumentSet("int", literal(42, LiteralKind.INT), "42"),
            argumentSet("long", literal(7L, LiteralKind.LONG), "7L"),
            argumentSet("double", literal(0.5, LiteralKind.DOUBLE), "0.5"),
            argumentSet("float", literal(0.1f, LiteralKind.FLOAT), "0.1f"),
            argumentSet("float NaN", literal(Float.NaN, LiteralKind.FLOAT), "Float.NaN"),
            argumentSet("float negative infinity", literal(Float.NEGATIVE_INFINITY, LiteralKind.FLOAT), "Float.NEGATIVE_INFINITY"),
            argumentSet("java float", new JavaFloat(variable("ratio", VariableKind.STATE)), "self.ratio"),
            argumentSet("float cast of an int", cast(NumericType.INT, NumericType.FLOAT, variable("count", VariableKind.STATE)), "(float) self.count"),
            argumentSet("NaN", literal(Double.NaN, LiteralKind.DOUBLE), "Double.NaN"),
            argumentSet("negative infinity", literal(Double.NEGATIVE_INFINITY, LiteralKind.DOUBLE), "Double.NEGATIVE_INFINITY"),
            argumentSet("string", literal("Привіт \"x\"", LiteralKind.STRING), "\"\\u041f\\u0440\\u0438\\u0432\\u0456\\u0442 \\\"x\\\"\""),

            argumentSet("concatenation", binary(literal("n=", LiteralKind.STRING), BinaryOperator.ADD, variable("count", VariableKind.STATE)), "\"n=\" + self.count"),
            argumentSet("equality stays ==", binary(variable("a", VariableKind.STATE), BinaryOperator.EQUAL, literal(1, LiteralKind.INT)), "self.a == 1"),
            argumentSet("not", new UnaryExpression(UnaryOperator.NOT, variable("open", VariableKind.STATE), AT), "!self.open"),
            argumentSet("negation of a negative literal", new UnaryExpression(UnaryOperator.NEGATE, literal(-1, LiteralKind.INT), AT), "- -1"),
            argumentSet("condition", new ConditionExpression(variable("open", VariableKind.STATE), literal("a", LiteralKind.STRING), literal("b", LiteralKind.STRING), AT), "self.open ? \"a\" : \"b\""),
            argumentSet("parenthesis and truncating divide",
                    new TruncatingDivide(new ParenthesisExpression(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, literal(1, LiteralKind.INT))), literal(2, LiteralKind.INT), AT),
                    "(self.a + 1) / 2"),
            argumentSet("parenthesis and integral remainder",
                    new IntegralRemainder(new ParenthesisExpression(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, literal(1, LiteralKind.INT))), literal(2, LiteralKind.INT), AT),
                    "(self.a + 1) % 2"),
            argumentSet("remainder of a double", binary(variable("ratio", VariableKind.STATE), BinaryOperator.REMAINDER, literal(2.5, LiteralKind.DOUBLE)), "self.ratio % 2.5"),
            argumentSet("java double", new JavaDouble(variable("ratio", VariableKind.STATE)), "self.ratio"),
            argumentSet("non-null", new NonNull(variable("name", VariableKind.STATE)), "self.name"),
            argumentSet("member of a non-null condition",
                    new MemberExpression("title", new NonNull(new ConditionExpression(variable("open", VariableKind.STATE), variable("a", VariableKind.STATE), variable("b", VariableKind.STATE), AT)), AT),
                    "(self.open ? self.a : self.b).title()"),
            argumentSet("int sum", new ArithmeticResult(NumericType.INT, binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))), "self.a + self.b"),
            argumentSet("int product", new ArithmeticResult(NumericType.INT, binary(variable("a", VariableKind.STATE), BinaryOperator.MULTIPLY, variable("b", VariableKind.STATE))), "self.a * self.b"),
            argumentSet("int cast of a double", cast(NumericType.DOUBLE, NumericType.INT, variable("ratio", VariableKind.STATE)), "(int) self.ratio"),
            argumentSet("long cast of a double", cast(NumericType.DOUBLE, NumericType.LONG, variable("ratio", VariableKind.STATE)), "(long) self.ratio"),
            argumentSet("double cast of an int", cast(NumericType.INT, NumericType.DOUBLE, variable("count", VariableKind.STATE)), "(double) self.count"),
            argumentSet("short cast of an int", cast(NumericType.INT, NumericType.SHORT, variable("count", VariableKind.STATE)), "(short) self.count"),
            argumentSet("byte cast of a double", cast(NumericType.DOUBLE, NumericType.BYTE, variable("ratio", VariableKind.STATE)), "(byte) self.ratio"),
            argumentSet("int cast of a sum",
                    cast(NumericType.LONG, NumericType.INT, binary(variable("total", VariableKind.STATE), BinaryOperator.ADD, literal(1L, LiteralKind.LONG))),
                    "(int) (self.total + 1L)"),
            argumentSet("int cast of a negation", cast(NumericType.DOUBLE, NumericType.INT, new UnaryExpression(UnaryOperator.NEGATE, variable("ratio", VariableKind.STATE), AT)), "(int) -self.ratio"),

            argumentSet("length of a string", standard(StandardFunction.STRING_LENGTH, variable("name", VariableKind.STATE)), "self.name.length()"),
            argumentSet("length of a concatenation",
                    standard(StandardFunction.STRING_LENGTH, binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))),
                    "(self.a + self.b).length()"),
            argumentSet("empty string", standard(StandardFunction.STRING_IS_EMPTY, variable("name", VariableKind.STATE)), "self.name.isEmpty()"),
            argumentSet("contains", standard(StandardFunction.STRING_CONTAINS, variable("title", VariableKind.STATE), variable("query", VariableKind.STATE)), "self.title.contains(self.query)"),
            argumentSet("starts with", standard(StandardFunction.STRING_STARTS_WITH, literal("abc", LiteralKind.STRING), variable("query", VariableKind.STATE)), "\"abc\".startsWith(self.query)"),
            argumentSet("ends with a condition",
                    standard(StandardFunction.STRING_ENDS_WITH, variable("title", VariableKind.STATE), new ConditionExpression(variable("open", VariableKind.STATE), literal("a", LiteralKind.STRING), literal("b", LiteralKind.STRING), AT)),
                    "self.title.endsWith(self.open ? \"a\" : \"b\")"),
            argumentSet("upper case", standard(StandardFunction.STRING_TO_UPPER_CASE, variable("name", VariableKind.STATE)), "self.name.toUpperCase(java.util.Locale.ROOT)"),
            argumentSet("lower case", standard(StandardFunction.STRING_TO_LOWER_CASE, variable("name", VariableKind.STATE)), "self.name.toLowerCase(java.util.Locale.ROOT)"),
            argumentSet("substring to the end", standard(StandardFunction.STRING_SUBSTRING_FROM, variable("name", VariableKind.STATE), literal(1, LiteralKind.INT)),
                    "self.name.substring(1)"),
            argumentSet("substring", standard(StandardFunction.STRING_SUBSTRING, variable("name", VariableKind.STATE), literal(1, LiteralKind.INT), variable("end", VariableKind.STATE)),
                    "self.name.substring(1, self.end)"),
            argumentSet("trim", standard(StandardFunction.STRING_TRIM, variable("name", VariableKind.STATE)), "self.name.trim()"),
            argumentSet("strip of a concatenation",
                    standard(StandardFunction.STRING_STRIP, binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))),
                    "(self.a + self.b).strip()"),
            argumentSet("blank", standard(StandardFunction.STRING_IS_BLANK, variable("name", VariableKind.STATE)), "self.name.isBlank()"),
            argumentSet("equals ignoring case", standard(StandardFunction.STRING_EQUALS_IGNORE_CASE, variable("name", VariableKind.STATE), literal("ann", LiteralKind.STRING)), "self.name.equalsIgnoreCase(\"ann\")"),
            argumentSet("equals", standard(StandardFunction.STRING_EQUALS, variable("name", VariableKind.STATE), literal("Ann", LiteralKind.STRING)), "self.name.equals(\"Ann\")"),
            argumentSet("equals of an Integer", standard(StandardFunction.INTEGER_EQUALS, variable("count", VariableKind.STATE), literal(3, LiteralKind.INT)), "self.count.equals(3)"),
            argumentSet("equals of a condition",
                    standard(StandardFunction.ENUM_EQUALS, new ConditionExpression(variable("open", VariableKind.STATE), variable("a", VariableKind.STATE), variable("b", VariableKind.STATE), AT), variable("c", VariableKind.STATE)),
                    "(self.open ? self.a : self.b).equals(self.c)"),
            argumentSet("an int from a text", standard(StandardFunction.INTEGER_PARSE_INT, variable("name", VariableKind.STATE)), "Integer.parseInt(self.name)"),
            argumentSet("a Long from a text", standard(StandardFunction.LONG_VALUE_OF, variable("name", VariableKind.STATE)), "Long.valueOf(self.name)"),
            argumentSet("a double from a text", standard(StandardFunction.DOUBLE_PARSE_DOUBLE, variable("name", VariableKind.STATE)), "Double.parseDouble(self.name)"),
            argumentSet("max", standard(StandardFunction.MATH_MAX_INT, variable("a", VariableKind.STATE), variable("b", VariableKind.STATE)), "Math.max(self.a, self.b)"),
            argumentSet("signum", standard(StandardFunction.MATH_SIGNUM_DOUBLE, variable("n", VariableKind.STATE)), "Math.signum(self.n)"),
            argumentSet("name of an enum", standard(StandardFunction.ENUM_NAME, variable("mood", VariableKind.STATE)), "self.mood.name()"),
            argumentSet("member", new MemberExpression("title", variable("task", VariableKind.LOOP_ITEM), AT), "task$.title()"),
            argumentSet("member of a condition",
                    new MemberExpression("title", new ConditionExpression(variable("open", VariableKind.STATE), variable("a", VariableKind.STATE), variable("b", VariableKind.STATE), AT), AT),
                    "(self.open ? self.a : self.b).title()"),
            argumentSet("size", new ListSize(variable("tasks", VariableKind.STATE), AT), "self.tasks.size()"),
            argumentSet("list as a List", new ListSnapshot(new NonNull(variable("tasks", VariableKind.STATE)), AT), "self.tasks.toList()"),
            argumentSet("query as a List", new ListSnapshot(new ListQuery(variable("tasks", VariableKind.PROP), List.of(ListStage.REVERSED), AT), AT),
                    "self.tasks.reversed().toList()"),
            argumentSet("size of a query", new ListSize(new ListQuery(variable("tasks", VariableKind.PROP), List.of(ListStage.REVERSED), AT), AT),
                    "self.tasks.reversed().size()"),
            argumentSet("query",
                    new ListQuery(variable("tasks", VariableKind.STATE), List.of(
                            new ListStage.Where(variable("t", VariableKind.LOCAL), new MemberExpression("done", variable("t", VariableKind.LOCAL), AT)),
                            new ListStage.SortedBy("title"),
                            ListStage.REVERSED), AT),
                    "self.tasks.where(t$ -> t$.done()).sortedBy($it -> $it.title()).reversed()"),

            argumentSet("value of a loop item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.VALUE), "task$"),
            argumentSet("value of a ref prop", read(variable("task", VariableKind.PROP), RefFacet.VALUE), "self.task.get()"),
            argumentSet("index of a ref prop", read(variable("task", VariableKind.PROP), RefFacet.INDEX), "self.task.index()"),
            argumentSet("component of a ref prop as a place",
                    new ItemPlace(variable("task", VariableKind.PROP), List.of("meta", "note"), AT), "self.task.get().meta().note()"),
            argumentSet("component of a loop item as a place",
                    new ItemPlace(variable("task", VariableKind.LOOP_ITEM), List.of("title"), AT), "task$.title()"),

            argumentSet("record", new RecordValue(TypeRef.declared("app", "Item"), List.of(new FieldValue("id", variable("n", VariableKind.STATE)), new FieldValue("title", literal("a", LiteralKind.STRING))), AT), "new Item(self.n, \"a\")"),
            argumentSet("generic record", new RecordValue(TypeRef.declared("app", "Box", TypeRef.declared("app", "Item")), List.of(new FieldValue("item", variable("item", VariableKind.STATE))), AT), "new Box<Item>(self.item)"),
            argumentSet("member of a record", new MemberExpression("id", new RecordValue(TypeRef.declared("app", "Item"), List.of(new FieldValue("id", variable("n", VariableKind.STATE))), AT), AT), "new Item(self.n).id()"),

            argumentSet("callback", new HandlerExpression(null, List.of(variable("a", VariableKind.LOCAL), variable("b", VariableKind.LOCAL)), new BlockExpression(List.of(), AT), AT), "Callbacks::none"),
            argumentSet("server callback", new HandlerExpression(null, TypeRef.declared("app", "Save", TypeRef.declared("app", "Notes")), List.of(variable("e", VariableKind.EVENT)), new BlockExpression(List.of(), AT), AT), "(Save<Notes>) Callbacks::none"),
            argumentSet("callback without parameters", new HandlerExpression(null, List.of(), new BlockExpression(List.of(), AT), AT), "Callbacks::none"),

            argumentSet("pending handler on the server", new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, AT), "false"),
            argumentSet("failed handler on the server", new StatusRead(StatusOwner.handler("save"), StatusFacet.FAILED, AT), "false"),
            argumentSet("failure of a type on the server", new FailedWith(StatusOwner.handler("save"), "app.Notes$Invalid", AT), "false"),
            argumentSet("error message on the server", new StatusRead(StatusOwner.handler("save"), StatusFacet.ERROR, AT), "((String) null)"),
            argumentSet("length of the error message on the server",
                    new MemberExpression("length", new StatusRead(StatusOwner.handler("save"), StatusFacet.ERROR, AT), AT), "((String) null).length()"),
            argumentSet("details on the server",
                    new MemberExpression("size", new DetailsOf(StatusOwner.handler("save"), "app.Notes$Invalid", TypeRef.declared("java.util", "List", TypeRef.declared("java.lang", "String")), AT), AT),
                    "((List<String>) null).size()"),
            argumentSet("shared constant", new SharedConstant("app.Forms", "EMAIL", AT), "Forms.EMAIL"),
            argumentSet("call of an isomorphic function",
                    new IsomorphicCall(new JsExport("acme/forms.js", "valid"), "app.Forms", "isValid", List.of(new SharedConstant("app.Forms", "EMAIL", AT), literal("a", LiteralKind.STRING)), AT),
                    "Forms.isValid(Forms.EMAIL, \"a\")"),
            argumentSet("call of a static method",
                    new FunctionCall("app.Format", "money", true, function("sum"), List.of(literal("a", LiteralKind.STRING)), AT),
                    "Format.money(\"a\")"),
            argumentSet("call of a method of a record",
                    new FunctionCall("app.Score", "label", false, function("this", "by"), List.of(literal("a", LiteralKind.STRING), literal("b", LiteralKind.STRING)), AT),
                    "\"a\".label(\"b\")"),
            argumentSet("call of a method of the component",
                    new ComponentMethodCall("label", new FunctionBody(List.of(), new BlockExpression(List.of(), AT), AT), List.of(literal("a", LiteralKind.STRING)), AT),
                    "self.label(\"a\")"),
            argumentSet("shared constant of a nested class", new SharedConstant("app.Forms.Rules", "EMAIL", AT), "Rules.EMAIL"),
            argumentSet("value of a query", new MemberExpression("size", new QueryData("found", AT), AT), "self.found.data().size()"),
            argumentSet("pending query on the server", new StatusRead(StatusOwner.query("found"), StatusFacet.PENDING, AT), "false"),
            argumentSet("failed query on the server", new StatusRead(StatusOwner.query("found"), StatusFacet.FAILED, AT), "QueryStatus.isFailed(self.found)"),
            argumentSet("error message of a query", new StatusRead(StatusOwner.query("found"), StatusFacet.ERROR, AT), "QueryStatus.errorOf(self.found)"),
            argumentSet("failure of a query with a type", new FailedWith(StatusOwner.query("found"), "app.Notes$Invalid", AT),
                    "QueryStatus.failedWith(self.found, \"app.Notes$Invalid\")"),
            argumentSet("details of a query",
                    new MemberExpression("size", new DetailsOf(StatusOwner.query("found"), "app.Notes$Invalid", TypeRef.declared("java.util", "List", TypeRef.declared("java.lang", "String")), AT), AT),
                    "QueryStatus.<List<String>>detailsOf(self.found, \"app.Notes$Invalid\").size()"),
            argumentSet("int sum of a list",
                    new ListSum(variable("lines", VariableKind.STATE), variable("l", VariableKind.LOCAL), new MemberExpression("qty", variable("l", VariableKind.LOCAL), AT), NumericType.INT, AT),
                    "self.lines.sumOfInt(l$ -> l$.qty())"),
            argumentSet("double sum of a list",
                    new ListSum(variable("lines", VariableKind.STATE), variable("l", VariableKind.LOCAL), new MemberExpression("price", variable("l", VariableKind.LOCAL), AT), NumericType.DOUBLE, AT),
                    "self.lines.sumOfDouble(l$ -> l$.price())")
    );

    @ParameterizedTest
    @FieldSource("printArguments")
    void print(Expression expression, String expected) {
        assertEquals(expected, expressions.print(expression));
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("assignment", new AssignmentExpression(variable("count", VariableKind.STATE), literal(1, LiteralKind.INT), AT)),
            argumentSet("increment", new UnaryExpression(UnaryOperator.POSTFIX_INCREMENT, variable("count", VariableKind.STATE), AT)),
            argumentSet("add to a list", new ListAdd(variable("tasks", VariableKind.STATE), literal("a", LiteralKind.STRING), ListEnd.LAST, AT)),
            argumentSet("clear a list", new ListClear(variable("tasks", VariableKind.STATE), AT)),
            argumentSet("remove rows of a list", new ListRemoveIf(variable("tasks", VariableKind.STATE), new ListStage.Where(variable("t", VariableKind.LOCAL), variable("t", VariableKind.LOCAL)), AT)),
            argumentSet("event", variable("event", VariableKind.EVENT)),
            argumentSet("text node", new TextNode(literal("a", LiteralKind.STRING), AT)),
            argumentSet("error", Expression.ERROR),
            argumentSet("position of an item that no loop counts", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.FIRST)),
            argumentSet("call of a callback", new CallbackCall(variable("onPress", VariableKind.PROP), List.of(), AT)),
            argumentSet("return", new ReturnStatement(AT)),
            argumentSet("if", new IfStatement(variable("open", VariableKind.STATE), new ReturnStatement(AT), null, AT)),
            argumentSet("server run", new ServerRun("app.Notes", "add", 0, 0, List.of(), List.of(), false, AT)),
            argumentSet("clear of an error", new ClearError(StatusOwner.handler("save"), AT)),
            argumentSet("refetch of a query", new QueryRefetch("found", AT)),
            argumentSet("call of a client function", new ClientCall(new JsExport("acme/charts.js", "draw"), List.of(), AT)),
            argumentSet("read of a widget", new WidgetRead("chart", AT)),
            argumentSet("call of a widget", new WidgetCall(new WidgetRead("chart", AT), "zoom", List.of(), AT)),
            argumentSet("mount of a widget", new WidgetMount(new JsExport("acme/charts.js", "line"), List.of(), null, AT))
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void reject(Expression expression) {
        assertThrows(IllegalArgumentException.class, () -> expressions.print(expression));
    }

    @Test
    void fieldWithAnAccessor_isReadThroughIt() {
        var accessors = new JavaExpressions(java, FieldAccess.ACCESSOR);

        assertEquals("self.label()", accessors.print(new VariableExpression("label", VariableKind.REACTIVE_PROP, Position.NONE)));
        assertEquals("self.label", expressions.print(new VariableExpression("label", VariableKind.REACTIVE_PROP, Position.NONE)));
        assertEquals("item$", accessors.print(new VariableExpression("item", VariableKind.LOOP_ITEM, Position.NONE)));
    }

    @Test
    void listValue_isACallOfReactiveListOf_thatImportsIt() {
        var printed = expressions.print(new ListValue(List.of(new LiteralExpression("a", LiteralKind.STRING, AT), variable("draft", VariableKind.STATE)), AT));

        assertEquals("ReactiveList.of(\"a\", self.draft)", printed);
        assertTrue(java.finish().contains("import ua.danyazero.obsession.api.list.ReactiveList;\n"));
    }

    @Test
    void enumConstant_importsItsType() {
        var printed = expressions.print(new EnumConstantExpression("app.model.Status", "DONE", AT));

        assertEquals("Status.DONE", printed);
        assertTrue(java.finish().contains("import app.model.Status;\n"));
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression literal(Object value, LiteralKind kind) {
        return new LiteralExpression(value, kind, AT);
    }

    private static NumericCast cast(NumericType from, NumericType to, Expression value) {
        return new NumericCast(from, to, value, AT);
    }

    private static StandardCall standard(StandardFunction function, Expression... arguments) {
        return new StandardCall(function, List.of(arguments), AT);
    }

    private static BinaryExpression binary(Expression left, BinaryOperator operator, Expression right) {
        return new BinaryExpression(left, operator, right, AT);
    }

    private static RefRead read(Expression ref, RefFacet facet) {
        return new RefRead(ref, facet, AT);
    }

    private static FunctionBody function(String... parameters) {
        var variables = Arrays.stream(parameters)
                .map(it -> new VariableExpression(it, VariableKind.LOCAL, AT))
                .toList();

        return new FunctionBody(variables, new BlockExpression(List.of(), AT), AT);
    }
}
