package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JsExpressionsTest {

    private static final Position AT = Position.NONE;

    private final JsExpressions expressions = new JsExpressions();

    static List<Arguments> valueArguments = List.of(
            argumentSet("state", variable("count", VariableKind.STATE), "$count()"),
            argumentSet("reactive prop", variable("title", VariableKind.REACTIVE_PROP), "p.title()"),
            argumentSet("prop", variable("title", VariableKind.PROP), "p.title"),
            argumentSet("local", variable("total", VariableKind.LOCAL), "total$"),
            argumentSet("event", variable("event", VariableKind.EVENT), "event$"),
            argumentSet("loop item", variable("task", VariableKind.LOOP_ITEM), "task$"),

            argumentSet("null", literal(null, LiteralKind.NULL), "null"),
            argumentSet("boolean", literal(false, LiteralKind.BOOLEAN), "false"),
            argumentSet("int", literal(42, LiteralKind.INT), "42"),
            argumentSet("long without a suffix", literal(7L, LiteralKind.LONG), "7"),
            argumentSet("double", literal(0.5, LiteralKind.DOUBLE), "0.5"),
            argumentSet("NaN", literal(Double.NaN, LiteralKind.DOUBLE), "NaN"),
            argumentSet("negative infinity", literal(Double.NEGATIVE_INFINITY, LiteralKind.DOUBLE), "-Infinity"),
            argumentSet("string", literal("Привіт \"x\"", LiteralKind.STRING), "\"Привіт \\\"x\\\"\""),
            argumentSet("enum constant as a string", new EnumConstantExpression("app.model.Status", "DONE", AT), "\"DONE\""),

            argumentSet("concatenation", binary(literal("n=", LiteralKind.STRING), BinaryOperator.ADD, variable("count", VariableKind.STATE)), "\"n=\" + $count()"),
            argumentSet("equality is strict", binary(variable("a", VariableKind.STATE), BinaryOperator.EQUAL, literal(1, LiteralKind.INT)), "$a() === 1"),
            argumentSet("inequality is strict", binary(variable("a", VariableKind.STATE), BinaryOperator.NOT_EQUAL, literal(null, LiteralKind.NULL)), "$a() !== null"),
            argumentSet("and", binary(variable("a", VariableKind.STATE), BinaryOperator.AND, variable("b", VariableKind.STATE)), "$a() && $b()"),
            argumentSet("not", new UnaryExpression(UnaryOperator.NOT, variable("open", VariableKind.STATE), AT), "!$open()"),
            argumentSet("negation of a negative literal", new UnaryExpression(UnaryOperator.NEGATE, literal(-1, LiteralKind.INT), AT), "- -1"),
            argumentSet("condition", new ConditionExpression(variable("open", VariableKind.STATE), literal("a", LiteralKind.STRING), literal("b", LiteralKind.STRING), AT), "$open() ? \"a\" : \"b\""),
            argumentSet("truncating divide",
                    new TruncatingDivide(new ParenthesisExpression(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, literal(1, LiteralKind.INT))), literal(2, LiteralKind.INT), AT),
                    "Math.trunc(($a() + 1) / 2)"),
            argumentSet("java double", new JavaDouble(variable("ratio", VariableKind.STATE)), "_fd($ratio())"),

            argumentSet("member", new MemberExpression("title", variable("task", VariableKind.LOOP_ITEM), AT), "task$.title"),
            argumentSet("member of a condition",
                    new MemberExpression("title", new ConditionExpression(variable("open", VariableKind.STATE), variable("a", VariableKind.STATE), variable("b", VariableKind.STATE), AT), AT),
                    "($open() ? $a() : $b()).title"),
            argumentSet("record", new RecordValue(List.of(new FieldValue("title", literal("a", LiteralKind.STRING)), new FieldValue("done", literal(false, LiteralKind.BOOLEAN))), AT),
                    "{ title: \"a\", done: false }"),
            argumentSet("empty record", new RecordValue(List.of(), AT), "{}"),
            argumentSet("record patch", new RecordPatch(variable("task", VariableKind.LOCAL), List.of(new FieldValue("done", literal(true, LiteralKind.BOOLEAN))), AT),
                    "{ ...task$, done: true }"),

            argumentSet("value of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.VALUE), "task$.value()"),
            argumentSet("pending of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.PENDING), "task$.pending()"),
            argumentSet("error of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.ERROR), "task$.error()"),
            argumentSet("index of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.INDEX), "task$.index()"),
            argumentSet("first of a ref prop", read(variable("task", VariableKind.PROP), RefFacet.FIRST), "p.task.first()"),
            argumentSet("last of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.LAST), "task$.last()"),

            argumentSet("size", new ListSize(variable("tasks", VariableKind.STATE), AT), "$tasks().length"),
            argumentSet("query",
                    new ListQuery(variable("tasks", VariableKind.STATE), List.of(
                            new ListStage.Where(variable("t", VariableKind.LOCAL), new MemberExpression("done", variable("t", VariableKind.LOCAL), AT)),
                            new ListStage.SortedBy("title"),
                            ListStage.REVERSED), AT),
                    "_q($tasks(), [_where((t$) => t$.done), _sortedBy(\"title\"), _reversed])")
    );

    @ParameterizedTest
    @FieldSource("valueArguments")
    void value(Expression expression, String expected) {
        assertEquals(expected, expressions.value(expression));
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("field", variable("limit", VariableKind.FIELD)),
            argumentSet("assignment", new AssignmentExpression(variable("count", VariableKind.STATE), literal(1, LiteralKind.INT), AT)),
            argumentSet("increment", new UnaryExpression(UnaryOperator.POSTFIX_INCREMENT, variable("count", VariableKind.STATE), AT)),
            argumentSet("add to a list", new ListAdd(variable("tasks", VariableKind.STATE), literal("a", LiteralKind.STRING), AT)),
            argumentSet("handler", new HandlerExpression(List.of(), new BlockExpression(List.of(), AT), AT)),
            argumentSet("text node", new TextNode(literal("a", LiteralKind.STRING), AT)),
            argumentSet("error", Expression.ERROR)
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void reject(Expression expression) {
        assertThrows(IllegalArgumentException.class, () -> expressions.value(expression));
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression literal(Object value, LiteralKind kind) {
        return new LiteralExpression(value, kind, AT);
    }

    private static BinaryExpression binary(Expression left, BinaryOperator operator, Expression right) {
        return new BinaryExpression(left, operator, right, AT);
    }

    private static RefRead read(Expression ref, RefFacet facet) {
        return new RefRead(ref, facet, AT);
    }
}
