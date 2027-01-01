package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JsExpressionsTest {

    private static final Position AT = Position.NONE;

    private static final List<JsExport> FUNCTIONS = List.of(
            new JsExport("acme/charts.js", "draw"), new JsExport("acme/charts.js", "read"),
            new JsExport("acme/forms.js", "ready"), new JsExport("acme/forms.js", "valid"));

    private final JsExpressions expressions = new JsExpressions(new Imports(RuntimeFixture.MANIFEST, FUNCTIONS));

    static List<Arguments> valueArguments = List.of(
            argumentSet("state", variable("count", VariableKind.STATE), "$count()"),
            argumentSet("reactive prop", variable("title", VariableKind.REACTIVE_PROP), "p.title()"),
            argumentSet("bound field", variable("value", VariableKind.BOUND), "p.value()"),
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
            argumentSet("read of a widget", new WidgetRead("chart", AT), "widget$chart.get()"),
            argumentSet("comparison of a widget with null",
                    new BinaryExpression(new WidgetRead("chart", AT), BinaryOperator.NOT_EQUAL, literal(null, LiteralKind.NULL), AT), "widget$chart.get() !== null"),
            argumentSet("call of a widget", widget("zoom", variable("count", VariableKind.STATE), literal(2, LiteralKind.INT)),
                    "nonNull(widget$chart.get()).zoom($count(), 2) ?? null"),
            argumentSet("call of a widget in an operand",
                    new BinaryExpression(literal("a", LiteralKind.STRING), BinaryOperator.ADD, widget("title"), AT), "\"a\" + (nonNull(widget$chart.get()).title() ?? null)"),
            argumentSet("field of the result of a widget", new MemberExpression("title", new NonNull(widget("point")), AT),
                    "nonNull(nonNull(widget$chart.get()).point()).title"),
            argumentSet("shared constant", new SharedConstant("app.Forms", "EMAIL", AT), "u.constant(\"app.Forms#EMAIL\")"),
            argumentSet("field of a shared constant", new MemberExpression("title", new NonNull(new SharedConstant("app.Forms", "EMAIL", AT)), AT), "nonNull(u.constant(\"app.Forms#EMAIL\")).title"),
            argumentSet("steps over a shared constant", new ListQuery(new SharedConstant("app.Forms", "FIELDS", AT), List.of(ListStage.REVERSED), AT), "query(u.constant(\"app.Forms#FIELDS\"), [reversed])"),
            argumentSet("call of a client function", client("draw", variable("points", VariableKind.STATE), literal(2, LiteralKind.INT)), "_x0($points(), 2) ?? null"),
            argumentSet("call of an isomorphic function", isomorphic("valid", new SharedConstant("app.Forms", "EMAIL", AT), variable("email", VariableKind.STATE)),
                    "_x3(u.constant(\"app.Forms#EMAIL\"), $email()) ?? null"),
            argumentSet("call in a call", client("draw", client("read")), "_x0(_x1() ?? null) ?? null"),
            argumentSet("result of a function compared with null", binary(client("read"), BinaryOperator.EQUAL, literal(null, LiteralKind.NULL)), "(_x1() ?? null) === null"),
            argumentSet("result of a function in a concatenation", binary(literal("n=", LiteralKind.STRING), BinaryOperator.ADD, client("read")), "\"n=\" + (_x1() ?? null)"),
            argumentSet("results of two functions joined with and", binary(isomorphic("valid"), BinaryOperator.AND, isomorphic("ready")), "(_x3() ?? null) && (_x2() ?? null)"),
            argumentSet("negated result of a function", new UnaryExpression(UnaryOperator.NOT, isomorphic("valid"), AT), "!(_x3() ?? null)"),
            argumentSet("negative result of a function", new UnaryExpression(UnaryOperator.NEGATE, client("read"), AT), "-(_x1() ?? null)"),
            argumentSet("int sum with the result of a function", int32(binary(client("read"), BinaryOperator.ADD, literal(1, LiteralKind.INT))), "((_x1() ?? null) + 1) | 0"),
            argumentSet("cast of the result of a function", binary(cast(NumericType.INT, NumericType.LONG, client("read")), BinaryOperator.ADD, literal(1L, LiteralKind.LONG)), "(_x1() ?? null) + 1"),
            argumentSet("equals with the result of a function", standard(StandardFunction.STRING_EQUALS, literal("a", LiteralKind.STRING), client("read")), "(\"a\" === (_x1() ?? null))"),
            argumentSet("field of the result of a function", new MemberExpression("title", new NonNull(client("read")), AT), "nonNull(_x1()).title"),
            argumentSet("result of a function in a condition", new ConditionExpression(isomorphic("valid"), client("read"), literal("", LiteralKind.STRING), AT), "_x3() ?? null ? _x1() ?? null : \"\""),
            argumentSet("equals with a cast to int", standard(StandardFunction.INTEGER_EQUALS, new NonNull(variable("size", VariableKind.STATE)), cast(NumericType.LONG, NumericType.INT, variable("total", VariableKind.STATE))),
                    "(nonNull($size()) === ($total() | 0))"),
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
                    "intDivide($a() + 1, 2)"),
            argumentSet("integral remainder",
                    new IntegralRemainder(new ParenthesisExpression(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, literal(1, LiteralKind.INT))), literal(2, LiteralKind.INT), AT),
                    "intRemainder($a() + 1, 2)"),
            argumentSet("integral remainder in a sum",
                    int32(binary(new IntegralRemainder(variable("a", VariableKind.STATE), literal(10, LiteralKind.INT), AT), BinaryOperator.ADD, literal(1, LiteralKind.INT))),
                    "(intRemainder($a(), 10) + 1) | 0"),
            argumentSet("remainder of a double", binary(variable("ratio", VariableKind.STATE), BinaryOperator.REMAINDER, literal(2.5, LiteralKind.DOUBLE)), "$ratio() % 2.5"),
            argumentSet("java float", new JavaFloat(variable("ratio", VariableKind.STATE)), "formatFloat($ratio())"),
            argumentSet("float literal keeps its exact value", literal(0.1f, LiteralKind.FLOAT), "0.10000000149011612"),
            argumentSet("float sum", float32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))), "Math.fround($a() + $b())"),
            argumentSet("float product", float32(binary(variable("a", VariableKind.STATE), BinaryOperator.MULTIPLY, variable("b", VariableKind.STATE))), "Math.fround($a() * $b())"),
            argumentSet("float cast of an int", cast(NumericType.INT, NumericType.FLOAT, variable("count", VariableKind.STATE)), "Math.fround($count())"),
            argumentSet("float cast of a long", cast(NumericType.LONG, NumericType.FLOAT, variable("total", VariableKind.STATE)), "Math.fround($total())"),
            argumentSet("float cast of a double", cast(NumericType.DOUBLE, NumericType.FLOAT, variable("ratio", VariableKind.STATE)), "Math.fround($ratio())"),
            argumentSet("float cast of a short", cast(NumericType.SHORT, NumericType.FLOAT, variable("size", VariableKind.STATE)), "$size()"),
            argumentSet("double cast of a float", cast(NumericType.FLOAT, NumericType.DOUBLE, variable("weight", VariableKind.STATE)), "$weight()"),
            argumentSet("int cast of a float", cast(NumericType.FLOAT, NumericType.INT, variable("weight", VariableKind.STATE)), "toInt($weight())"),
            argumentSet("short cast of a float", cast(NumericType.FLOAT, NumericType.SHORT, variable("weight", VariableKind.STATE)), "(toInt($weight()) << 16) >> 16"),
            argumentSet("step of a float state", new ArithmeticResult(NumericType.FLOAT, new UnaryExpression(UnaryOperator.POSTFIX_INCREMENT, variable("weight", VariableKind.STATE), AT)), "postFloatStep($weight, 1)"),
            argumentSet("prefix step of a float local", new ArithmeticResult(NumericType.FLOAT, new UnaryExpression(UnaryOperator.PREFIX_DECREMENT, variable("weight", VariableKind.LOCAL), AT)), "(weight$ = Math.fround(weight$ - 1))"),
            argumentSet("postfix step of a float local", new ArithmeticResult(NumericType.FLOAT, new UnaryExpression(UnaryOperator.POSTFIX_INCREMENT, variable("weight", VariableKind.LOCAL), AT)), "[weight$, weight$ = Math.fround(weight$ + 1)][0]"),
            argumentSet("java double", new JavaDouble(variable("ratio", VariableKind.STATE)), "formatDouble($ratio())"),
            argumentSet("non-null", new NonNull(variable("name", VariableKind.STATE)), "nonNull($name())"),
            argumentSet("member of a non-null condition",
                    new MemberExpression("title", new NonNull(new ConditionExpression(variable("open", VariableKind.STATE), variable("a", VariableKind.STATE), variable("b", VariableKind.STATE), AT)), AT),
                    "nonNull($open() ? $a() : $b()).title"),
            argumentSet("int cast of a double", cast(NumericType.DOUBLE, NumericType.INT, variable("ratio", VariableKind.STATE)), "toInt($ratio())"),
            argumentSet("int cast of a product of doubles",
                    cast(NumericType.DOUBLE, NumericType.INT, new ParenthesisExpression(binary(variable("ratio", VariableKind.STATE), BinaryOperator.MULTIPLY, literal(2.5, LiteralKind.DOUBLE)))),
                    "toInt($ratio() * 2.5)"),
            argumentSet("long cast of a double", cast(NumericType.DOUBLE, NumericType.LONG, variable("ratio", VariableKind.STATE)), "toLong($ratio())"),
            argumentSet("int cast of a long", cast(NumericType.LONG, NumericType.INT, variable("total", VariableKind.STATE)), "$total() | 0"),
            argumentSet("int cast of a sum of longs",
                    cast(NumericType.LONG, NumericType.INT, new ParenthesisExpression(binary(variable("total", VariableKind.STATE), BinaryOperator.ADD, literal(1L, LiteralKind.LONG)))),
                    "($total() + 1) | 0"),
            argumentSet("int cast of a long in a sum",
                    binary(cast(NumericType.LONG, NumericType.INT, variable("total", VariableKind.STATE)), BinaryOperator.ADD, literal(1, LiteralKind.INT)),
                    "($total() | 0) + 1"),
            argumentSet("int cast of a long in a comparison",
                    binary(cast(NumericType.LONG, NumericType.INT, variable("total", VariableKind.STATE)), BinaryOperator.LESS, variable("count", VariableKind.STATE)),
                    "($total() | 0) < $count()"),
            argumentSet("int cast of an int", cast(NumericType.INT, NumericType.INT, variable("count", VariableKind.STATE)), "$count()"),
            argumentSet("short cast of an int", cast(NumericType.INT, NumericType.SHORT, variable("count", VariableKind.STATE)), "($count() << 16) >> 16"),
            argumentSet("short cast of a long", cast(NumericType.LONG, NumericType.SHORT, variable("total", VariableKind.STATE)), "($total() << 16) >> 16"),
            argumentSet("short cast of a double", cast(NumericType.DOUBLE, NumericType.SHORT, variable("ratio", VariableKind.STATE)), "(toInt($ratio()) << 16) >> 16"),
            argumentSet("short cast of a byte", cast(NumericType.BYTE, NumericType.SHORT, variable("small", VariableKind.STATE)), "$small()"),
            argumentSet("short cast of a sum",
                    cast(NumericType.INT, NumericType.SHORT, new ParenthesisExpression(binary(variable("count", VariableKind.STATE), BinaryOperator.ADD, literal(1, LiteralKind.INT)))),
                    "(($count() + 1) << 16) >> 16"),
            argumentSet("byte cast of a short", cast(NumericType.SHORT, NumericType.BYTE, variable("size", VariableKind.STATE)), "($size() << 24) >> 24"),
            argumentSet("byte cast of a double", cast(NumericType.DOUBLE, NumericType.BYTE, variable("ratio", VariableKind.STATE)), "(toInt($ratio()) << 24) >> 24"),
            argumentSet("int cast of a short", cast(NumericType.SHORT, NumericType.INT, variable("size", VariableKind.STATE)), "$size()"),
            argumentSet("double cast of a byte", cast(NumericType.BYTE, NumericType.DOUBLE, variable("small", VariableKind.STATE)), "$small()"),
            argumentSet("short cast of an int sum",
                    cast(NumericType.INT, NumericType.SHORT, int32(binary(variable("size", VariableKind.STATE), BinaryOperator.ADD, literal(300, LiteralKind.INT)))),
                    "(($size() + 300) << 16) >> 16"),
            argumentSet("byte cast of an int product",
                    cast(NumericType.INT, NumericType.BYTE, new ParenthesisExpression(int32(binary(variable("small", VariableKind.STATE), BinaryOperator.MULTIPLY, literal(2, LiteralKind.INT))))),
                    "(Math.imul($small(), 2) << 24) >> 24"),
            argumentSet("short step of a state as a value",
                    new ArithmeticResult(NumericType.SHORT, new UnaryExpression(UnaryOperator.POSTFIX_INCREMENT, variable("size", VariableKind.STATE), AT)),
                    "postIntStep($size, 1, 16)"),
            argumentSet("byte step of a local as a value",
                    new ArithmeticResult(NumericType.BYTE, new UnaryExpression(UnaryOperator.POSTFIX_DECREMENT, variable("small", VariableKind.LOCAL), AT)),
                    "(((small$ = ((small$ - 1) << 24) >> 24) + 1) << 24) >> 24"),
            argumentSet("short step of a local as a prefix value",
                    new ArithmeticResult(NumericType.SHORT, new UnaryExpression(UnaryOperator.PREFIX_INCREMENT, variable("size", VariableKind.LOCAL), AT)),
                    "(size$ = ((size$ + 1) << 16) >> 16)"),
            argumentSet("short cast of an int in a sum",
                    binary(cast(NumericType.INT, NumericType.SHORT, variable("count", VariableKind.STATE)), BinaryOperator.ADD, literal(1, LiteralKind.INT)),
                    "(($count() << 16) >> 16) + 1"),
            argumentSet("long cast of an int cast of a long in a sum",
                    binary(cast(NumericType.INT, NumericType.LONG, cast(NumericType.LONG, NumericType.INT, variable("total", VariableKind.STATE))), BinaryOperator.ADD, literal(1L, LiteralKind.LONG)),
                    "($total() | 0) + 1"),

            argumentSet("int sum", int32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))), "($a() + $b()) | 0"),
            argumentSet("int difference", int32(binary(variable("a", VariableKind.STATE), BinaryOperator.SUBTRACT, literal(1, LiteralKind.INT))), "($a() - 1) | 0"),
            argumentSet("int product", int32(binary(variable("a", VariableKind.STATE), BinaryOperator.MULTIPLY, variable("b", VariableKind.STATE))), "Math.imul($a(), $b())"),
            argumentSet("int product of a sum in parentheses",
                    int32(binary(new ParenthesisExpression(int32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, literal(1, LiteralKind.INT)))), BinaryOperator.MULTIPLY, variable("b", VariableKind.STATE))),
                    "Math.imul(($a() + 1) | 0, $b())"),
            argumentSet("int negation", int32(new UnaryExpression(UnaryOperator.NEGATE, variable("a", VariableKind.STATE), AT)), "-$a() | 0"),
            argumentSet("int sum in a comparison",
                    binary(int32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))), BinaryOperator.LESS, variable("c", VariableKind.STATE)),
                    "(($a() + $b()) | 0) < $c()"),
            argumentSet("int sum of an int sum",
                    int32(binary(int32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))), BinaryOperator.ADD, variable("c", VariableKind.STATE))),
                    "((($a() + $b()) | 0) + $c()) | 0"),
            argumentSet("int product in a sum",
                    binary(int32(binary(variable("a", VariableKind.STATE), BinaryOperator.MULTIPLY, variable("b", VariableKind.STATE))), BinaryOperator.ADD, variable("c", VariableKind.STATE)),
                    "Math.imul($a(), $b()) + $c()"),
            argumentSet("negation of an int sum",
                    new UnaryExpression(UnaryOperator.NEGATE, int32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))), AT),
                    "-(($a() + $b()) | 0)"),
            argumentSet("int sum as an argument",
                    new TruncatingDivide(int32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))), literal(2, LiteralKind.INT), AT),
                    "intDivide(($a() + $b()) | 0, 2)"),
            argumentSet("int sum in a condition",
                    new ConditionExpression(variable("open", VariableKind.STATE), int32(binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, literal(1, LiteralKind.INT))), variable("b", VariableKind.STATE), AT),
                    "$open() ? ($a() + 1) | 0 : $b()"),
            argumentSet("long cast of an int", cast(NumericType.INT, NumericType.LONG, variable("count", VariableKind.STATE)), "$count()"),
            argumentSet("double cast of an int", cast(NumericType.INT, NumericType.DOUBLE, variable("count", VariableKind.STATE)), "$count()"),
            argumentSet("double cast of a long", cast(NumericType.LONG, NumericType.DOUBLE, variable("total", VariableKind.STATE)), "$total()"),

            argumentSet("length of a string", standard(StandardFunction.STRING_LENGTH, variable("name", VariableKind.STATE)), "$name().length"),
            argumentSet("length of a concatenation",
                    standard(StandardFunction.STRING_LENGTH, binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))),
                    "($a() + $b()).length"),
            argumentSet("empty string", standard(StandardFunction.STRING_IS_EMPTY, variable("name", VariableKind.STATE)), "($name().length === 0)"),
            argumentSet("not an empty string",
                    new UnaryExpression(UnaryOperator.NOT, standard(StandardFunction.STRING_IS_EMPTY, variable("name", VariableKind.STATE)), AT),
                    "!($name().length === 0)"),
            argumentSet("contains", standard(StandardFunction.STRING_CONTAINS, variable("title", VariableKind.STATE), variable("query", VariableKind.STATE)), "$title().includes($query())"),
            argumentSet("starts with", standard(StandardFunction.STRING_STARTS_WITH, literal("abc", LiteralKind.STRING), variable("query", VariableKind.STATE)), "\"abc\".startsWith($query())"),
            argumentSet("ends with a condition",
                    standard(StandardFunction.STRING_ENDS_WITH, variable("title", VariableKind.STATE), new ConditionExpression(variable("open", VariableKind.STATE), literal("a", LiteralKind.STRING), literal("b", LiteralKind.STRING), AT)),
                    "$title().endsWith($open() ? \"a\" : \"b\")"),
            argumentSet("upper case", standard(StandardFunction.STRING_TO_UPPER_CASE, variable("name", VariableKind.STATE)), "$name().toUpperCase()"),
            argumentSet("lower case", standard(StandardFunction.STRING_TO_LOWER_CASE, variable("name", VariableKind.STATE)), "$name().toLowerCase()"),
            argumentSet("substring to the end", standard(StandardFunction.STRING_SUBSTRING_FROM, variable("name", VariableKind.STATE), literal(1, LiteralKind.INT)),
                    "substring($name(), 1)"),
            argumentSet("substring", standard(StandardFunction.STRING_SUBSTRING, variable("name", VariableKind.STATE), literal(1, LiteralKind.INT), variable("end", VariableKind.STATE)),
                    "substring($name(), 1, $end())"),
            argumentSet("trim", standard(StandardFunction.STRING_TRIM, variable("name", VariableKind.STATE)), "trim($name())"),
            argumentSet("strip of a concatenation",
                    standard(StandardFunction.STRING_STRIP, binary(variable("a", VariableKind.STATE), BinaryOperator.ADD, variable("b", VariableKind.STATE))),
                    "strip($a() + $b())"),
            argumentSet("blank", standard(StandardFunction.STRING_IS_BLANK, variable("name", VariableKind.STATE)), "isBlank($name())"),
            argumentSet("equals ignoring case", standard(StandardFunction.STRING_EQUALS_IGNORE_CASE, variable("name", VariableKind.STATE), literal("ann", LiteralKind.STRING)), "equalsIgnoreCase($name(), \"ann\")"),
            argumentSet("equals", standard(StandardFunction.STRING_EQUALS, variable("name", VariableKind.STATE), literal("Ann", LiteralKind.STRING)), "($name() === \"Ann\")"),
            argumentSet("not equals",
                    new UnaryExpression(UnaryOperator.NOT, standard(StandardFunction.STRING_EQUALS, variable("name", VariableKind.STATE), literal("Ann", LiteralKind.STRING)), AT),
                    "!($name() === \"Ann\")"),
            argumentSet("equals of an Integer", standard(StandardFunction.INTEGER_EQUALS, variable("count", VariableKind.STATE), literal(3, LiteralKind.INT)), "($count() === 3)"),
            argumentSet("equals of a Double", standard(StandardFunction.DOUBLE_EQUALS, variable("price", VariableKind.STATE), literal(0.5, LiteralKind.DOUBLE)), "Object.is($price(), 0.5)"),
            argumentSet("equals of a condition",
                    standard(StandardFunction.ENUM_EQUALS, new ConditionExpression(variable("open", VariableKind.STATE), variable("a", VariableKind.STATE), variable("b", VariableKind.STATE), AT), variable("c", VariableKind.STATE)),
                    "(($open() ? $a() : $b()) === $c())"),
            argumentSet("a byte from a text", standard(StandardFunction.BYTE_PARSE_BYTE, variable("name", VariableKind.STATE)), "parseByte($name())"),
            argumentSet("a short from a text", standard(StandardFunction.SHORT_PARSE_SHORT, variable("name", VariableKind.STATE)), "parseShort($name())"),
            argumentSet("an int from a text", standard(StandardFunction.INTEGER_PARSE_INT, variable("name", VariableKind.STATE)), "parseInt($name())"),
            argumentSet("an Integer from a text", standard(StandardFunction.INTEGER_VALUE_OF, variable("name", VariableKind.STATE)), "parseInt($name())"),
            argumentSet("a long from a text", standard(StandardFunction.LONG_PARSE_LONG, variable("name", VariableKind.STATE)), "parseLong($name())"),
            argumentSet("a double from a text", standard(StandardFunction.DOUBLE_PARSE_DOUBLE, new NonNull(variable("name", VariableKind.STATE))), "parseDouble(nonNull($name()))"),
            argumentSet("a Float from a text", standard(StandardFunction.FLOAT_VALUE_OF, new NonNull(variable("name", VariableKind.STATE))), "parseFloat(nonNull($name()))"),
            argumentSet("abs of an int", standard(StandardFunction.MATH_ABS_INT, variable("n", VariableKind.STATE)), "(Math.abs($n()) | 0)"),
            argumentSet("abs of a double", standard(StandardFunction.MATH_ABS_DOUBLE, variable("n", VariableKind.STATE)), "Math.abs($n())"),
            argumentSet("max", standard(StandardFunction.MATH_MAX_INT, variable("a", VariableKind.STATE), variable("b", VariableKind.STATE)), "Math.max($a(), $b())"),
            argumentSet("round of a float", standard(StandardFunction.MATH_ROUND_FLOAT, variable("n", VariableKind.STATE)), "toInt(Math.round($n()))"),
            argumentSet("round of a double", standard(StandardFunction.MATH_ROUND_DOUBLE, variable("n", VariableKind.STATE)), "toLong(Math.round($n()))"),
            argumentSet("signum", standard(StandardFunction.MATH_SIGNUM_DOUBLE, variable("n", VariableKind.STATE)), "Math.sign($n())"),
            argumentSet("ceil", standard(StandardFunction.MATH_CEIL, variable("n", VariableKind.STATE)), "Math.ceil($n())"),
            argumentSet("pow", standard(StandardFunction.MATH_POW, variable("a", VariableKind.STATE), variable("b", VariableKind.STATE)), "Math.pow($a(), $b())"),
            argumentSet("name of an enum", standard(StandardFunction.ENUM_NAME, variable("mood", VariableKind.STATE)), "$mood()"),
            argumentSet("member", new MemberExpression("title", variable("task", VariableKind.LOOP_ITEM), AT), "task$.title"),
            argumentSet("member of a condition",
                    new MemberExpression("title", new ConditionExpression(variable("open", VariableKind.STATE), variable("a", VariableKind.STATE), variable("b", VariableKind.STATE), AT), AT),
                    "($open() ? $a() : $b()).title"),
            argumentSet("record", new RecordValue(TypeRef.OBJECT, List.of(new FieldValue("title", literal("a", LiteralKind.STRING)), new FieldValue("done", literal(false, LiteralKind.BOOLEAN))), AT),
                    "{ title: \"a\", done: false }"),
            argumentSet("list of values", new ListValue(List.of(literal("a", LiteralKind.STRING), variable("draft", VariableKind.STATE)), AT), "[\"a\", $draft()]"),
            argumentSet("empty list of values", new ListValue(List.of(), AT), "[]"),
            argumentSet("empty record", new RecordValue(TypeRef.OBJECT, List.of(), AT), "{}"),
            argumentSet("record patch", new RecordPatch(variable("task", VariableKind.LOCAL), List.of(new FieldValue("done", literal(true, LiteralKind.BOOLEAN))), AT),
                    "{ ...task$, done: true }"),

            argumentSet("value of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.VALUE), "task$.value()"),
            argumentSet("index of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.INDEX), "task$.index()"),
            argumentSet("first of a ref prop", read(variable("task", VariableKind.PROP), RefFacet.FIRST), "p.task.first()"),
            argumentSet("last of an item", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.LAST), "task$.last()"),
            argumentSet("component of an item as a place", place(variable("task", VariableKind.LOOP_ITEM), "meta", "note"), "nonNull(task$.value().meta).note"),

            argumentSet("size", new ListSize(variable("tasks", VariableKind.STATE), AT), "$tasks().length"),
            argumentSet("list state as a List", new ListSnapshot(new NonNull(variable("tasks", VariableKind.STATE)), AT), "nonNull($tasks())"),
            argumentSet("list in a field of a state record as a List", new ListSnapshot(new NonNull(new MemberExpression("tasks", new NonNull(variable("project", VariableKind.STATE)), AT)), AT),
                    "nonNull(nonNull($project()).tasks)"),
            argumentSet("size of a prop that can be null", new ListSize(new NonNull(variable("tasks", VariableKind.PROP)), AT), "nonNull(p.tasks).length"),
            argumentSet("size of a reactive prop that can be null", new ListSize(new NonNull(variable("tasks", VariableKind.REACTIVE_PROP)), AT), "nonNull(p.tasks()).length"),
            argumentSet("query of a prop that can be null", new ListQuery(new NonNull(variable("tasks", VariableKind.PROP)), List.of(ListStage.REVERSED), AT),
                    "query(nonNull(p.tasks), [reversed])"),
            argumentSet("size of a list in a field of a state record",
                    new ListSize(new MemberExpression("tasks", new MemberExpression("team", variable("project", VariableKind.STATE), AT), AT), AT),
                    "field(stateOwner($project), \"team\", \"tasks\").length"),
            argumentSet("size of a list in a field of a checked state record",
                    new ListSize(new MemberExpression("tasks", new NonNull(new MemberExpression("team", new NonNull(variable("project", VariableKind.STATE)), AT)), AT), AT),
                    "field(stateOwner($project), \"team\", \"tasks\").length"),
            argumentSet("size of a list in a field of an item", new ListSize(nums(variable("g", VariableKind.LOOP_ITEM)), AT), "field(g$, \"nums\").length"),
            argumentSet("query of a list in a field of a field of an item",
                    new ListQuery(new MemberExpression("nums", new MemberExpression("g", read(variable("box", VariableKind.REACTIVE_PROP), RefFacet.VALUE), AT), AT), List.of(ListStage.REVERSED), AT),
                    "query(field(p.box(), \"g\", \"nums\"), [reversed])"),
            argumentSet("query",
                    new ListQuery(variable("tasks", VariableKind.STATE), List.of(
                            new ListStage.Where(variable("t", VariableKind.LOCAL), new MemberExpression("done", variable("t", VariableKind.LOCAL), AT)),
                            new ListStage.SortedBy("title"),
                            ListStage.REVERSED), AT),
                    "query($tasks(), [where((t$) => t$.done), sortedBy(\"title\"), reversed])"),
            argumentSet("assignment of state", assign(variable("count", VariableKind.STATE), literal(1, LiteralKind.INT)), "setValue($count, 1)"),
            argumentSet("assignment of a local", assign(variable("total", VariableKind.LOCAL), literal(1, LiteralKind.INT)), "total$ = 1"),
            argumentSet("prefix increment of state", step(UnaryOperator.PREFIX_INCREMENT, variable("count", VariableKind.STATE)), "preStep($count, 1)"),
            argumentSet("postfix decrement of state", step(UnaryOperator.POSTFIX_DECREMENT, variable("count", VariableKind.STATE)), "postStep($count, -1)"),
            argumentSet("assignment of a bound field", assign(variable("value", VariableKind.BOUND), literal("", LiteralKind.STRING)), "setValue(p.value, \"\")"),
            argumentSet("prefix increment of a bound field", step(UnaryOperator.PREFIX_INCREMENT, variable("value", VariableKind.BOUND)), "preStep(p.value, 1)"),
            argumentSet("postfix decrement of a bound field", step(UnaryOperator.POSTFIX_DECREMENT, variable("value", VariableKind.BOUND)), "postStep(p.value, -1)"),
            argumentSet("assignment of a component of a row item", assign(place(variable("task", VariableKind.LOOP_ITEM), "title"), literal("", LiteralKind.STRING)),
                    "setValue(itemPlace(task$, \"title\"), \"\")"),
            argumentSet("postfix increment of a component of a row item", step(UnaryOperator.POSTFIX_INCREMENT, place(variable("task", VariableKind.LOOP_ITEM), "meta", "views")),
                    "postStep(itemPlace(task$, \"meta\", \"views\"), 1)"),
            argumentSet("prefix decrement of a local", step(UnaryOperator.PREFIX_DECREMENT, variable("i", VariableKind.LOCAL)), "--i$"),
            argumentSet("postfix increment of a local", step(UnaryOperator.POSTFIX_INCREMENT, variable("i", VariableKind.LOCAL)), "i$++"),
            argumentSet("checked postfix increment of state", step(UnaryOperator.POSTFIX_INCREMENT, new NonNull(variable("count", VariableKind.STATE))),
                    "(nonNull($count()), postStep($count, 1))"),
            argumentSet("checked increment of a component of a row item",
                    step(UnaryOperator.PREFIX_INCREMENT, new NonNull(place(variable("task", VariableKind.LOOP_ITEM), "count"))),
                    "(nonNull(task$.value().count), preStep(itemPlace(task$, \"count\"), 1))"),
            argumentSet("checked prefix decrement of a local", step(UnaryOperator.PREFIX_DECREMENT, new NonNull(variable("i", VariableKind.LOCAL))),
                    "(nonNull(i$), --i$)"),
            argumentSet("negation of a checked prefix decrement",
                    new UnaryExpression(UnaryOperator.NEGATE, step(UnaryOperator.PREFIX_DECREMENT, new NonNull(variable("i", VariableKind.LOCAL))), AT),
                    "-(nonNull(i$), --i$)"),
            argumentSet("negation of a prefix decrement", new UnaryExpression(UnaryOperator.NEGATE, step(UnaryOperator.PREFIX_DECREMENT, variable("i", VariableKind.LOCAL)), AT), "- --i$"),
            argumentSet("patch of an item", RefAction.patch(variable("task", VariableKind.LOOP_ITEM), List.of(new FieldValue("done", literal(true, LiteralKind.BOOLEAN))), AT), "task$.patch({ done: true })"),
            argumentSet("replace of an item", RefAction.replace(variable("task", VariableKind.LOOP_ITEM), variable("draft", VariableKind.STATE), AT), "task$.replace($draft())"),
            argumentSet("remove of an item", RefAction.remove(variable("task", VariableKind.LOOP_ITEM), AT), "task$.remove()"),
            argumentSet("add to a list", new ListAdd(variable("tasks", VariableKind.STATE), literal("a", LiteralKind.STRING), ListEnd.LAST, AT), "$tasks.add(\"a\")"),
            argumentSet("add to the start of a list", new ListAdd(variable("tasks", VariableKind.STATE), literal("a", LiteralKind.STRING), ListEnd.FIRST, AT), "$tasks.addFirst(\"a\")"),
            argumentSet("clear a list", new ListClear(variable("tasks", VariableKind.STATE), AT), "$tasks.clear()"),
            argumentSet("remove rows of a list",
                    new ListRemoveIf(variable("tasks", VariableKind.STATE), new ListStage.Where(variable("t", VariableKind.LOCAL), new MemberExpression("done", variable("t", VariableKind.LOCAL), AT)), AT),
                    "$tasks.removeIf((t$) => t$.done)"),
            argumentSet("int sum of a list",
                    new ListSum(variable("lines", VariableKind.STATE), variable("l", VariableKind.LOCAL), new MemberExpression("qty", variable("l", VariableKind.LOCAL), AT), NumericType.INT, AT),
                    "sumOfInt($lines(), (l$) => l$.qty)"),
            argumentSet("double sum of a list",
                    new ListSum(variable("lines", VariableKind.STATE), variable("l", VariableKind.LOCAL), new MemberExpression("price", variable("l", VariableKind.LOCAL), AT), NumericType.DOUBLE, AT),
                    "sumOfDouble($lines(), (l$) => l$.price)"),

            argumentSet("call of a callback", new CallbackCall(variable("onPress", VariableKind.PROP), List.of(), AT), "p.onPress()"),
            argumentSet("call of a callback with arguments",
                    new CallbackCall(variable("onChange", VariableKind.PROP), List.of(variable("count", VariableKind.STATE), literal(1, LiteralKind.INT)), AT),
                    "p.onChange($count(), 1)"),
            argumentSet("pending call of a handler", new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, AT), "status$save.pending()"),
            argumentSet("error of a handler", new StatusRead(StatusOwner.handler("save"), StatusFacet.ERROR, AT), "status$save.error()"),
            argumentSet("failure of a handler", new StatusRead(StatusOwner.handler("save"), StatusFacet.FAILED, AT), "status$save.failed()"),
            argumentSet("failure of a handler with a type", new FailedWith(StatusOwner.handler("save"), "app.Notes$LimitException", AT),
                    "status$save.failedWith(\"app.Notes$LimitException\")"),
            argumentSet("details of the error of a handler", new DetailsOf(StatusOwner.handler("save"), "app.InvalidException", TypeRef.declared("java.util", "List", TypeRef.declared("java.lang", "String")), AT),
                    "status$save.details(\"app.InvalidException\")"),
            argumentSet("value of a query", new MemberExpression("name", new NonNull(new QueryData("found", AT)), AT), "nonNull(query$found.data()).name"),
            argumentSet("pending query", new StatusRead(StatusOwner.query("found"), StatusFacet.PENDING, AT), "query$found.status.pending()"),
            argumentSet("failure of a query with a type", new FailedWith(StatusOwner.query("found"), "app.Notes$LimitException", AT),
                    "query$found.status.failedWith(\"app.Notes$LimitException\")"),
            argumentSet("steps over the list of a query", new ListQuery(new NonNull(new QueryData("found", AT)), List.of(ListStage.REVERSED), AT),
                    "query(nonNull(query$found.data()), [reversed])"),
            argumentSet("add to the list of a query", new ListAdd(new QueryData("found", AT), literal("a", LiteralKind.STRING), ListEnd.LAST, AT), "query$found.data.add(\"a\")")
    );

    @ParameterizedTest
    @FieldSource("valueArguments")
    void value(Expression expression, String expected) {
        assertEquals(expected, expressions.value(expression));
    }

    static List<Arguments> sourceArguments = List.of(
            argumentSet("list state", variable("tasks", VariableKind.STATE), "$tasks()"),
            argumentSet("prop", variable("tasks", VariableKind.PROP), "p.tasks"),
            argumentSet("list in a field of an item", nums(variable("g", VariableKind.LOOP_ITEM)), "field(g$, \"nums\")"),
            argumentSet("checked list in a field of an item", new NonNull(nums(variable("g", VariableKind.LOOP_ITEM))), "nonNull(field(g$, \"nums\"))"),
            argumentSet("list in a field of a state record", new MemberExpression("tasks", variable("project", VariableKind.STATE), AT),
                    "field(stateOwner($project), \"tasks\")"),
            argumentSet("list of a query", new QueryData("found", AT), "query$found.data()"),
            argumentSet("list in a field of the value of a query", new MemberExpression("tasks", new NonNull(new QueryData("project", AT)), AT),
                    "field(stateOwner(query$project.data), \"tasks\")"),
            argumentSet("list in a field of a local", new MemberExpression("nums", variable("g", VariableKind.LOCAL), AT), "g$.nums"),
            argumentSet("list in a field of a checked local", new MemberExpression("nums", new NonNull(variable("g", VariableKind.LOCAL)), AT), "nonNull(g$).nums")
    );

    @ParameterizedTest
    @FieldSource("sourceArguments")
    void source(Expression list, String expected) {
        assertEquals(expected, expressions.lists().source(list));
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("field", variable("limit", VariableKind.FIELD)),
            argumentSet("assignment of a prop", assign(variable("title", VariableKind.PROP), literal("a", LiteralKind.STRING))),
            argumentSet("increment of a loop item", step(UnaryOperator.POSTFIX_INCREMENT, variable("task", VariableKind.LOOP_ITEM))),
            argumentSet("add to a list of a prop", new ListAdd(variable("tasks", VariableKind.PROP), literal("a", LiteralKind.STRING), ListEnd.LAST, AT)),
            argumentSet("clear a list of a prop", new ListClear(variable("tasks", VariableKind.PROP), AT)),
            argumentSet("block", new BlockExpression(List.of(), AT)),
            argumentSet("text node", new TextNode(literal("a", LiteralKind.STRING), AT)),
            argumentSet("error", Expression.ERROR),
            argumentSet("call of a reactive prop", new CallbackCall(variable("title", VariableKind.REACTIVE_PROP), List.of(), AT)),
            argumentSet("declaration of a local", new LocalDeclaration(variable("saved", VariableKind.LOCAL), null, AT)),
            argumentSet("return", new ReturnStatement(AT)),
            argumentSet("mount of a widget", new WidgetMount(new JsExport("acme/charts.js", "line"), List.of(), null, AT))
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void reject(Expression expression) {
        assertThrows(IllegalArgumentException.class, () -> expressions.value(expression));
    }

    static List<Arguments> statementArguments = List.of(
            argumentSet("assignment of state", assign(variable("count", VariableKind.STATE), literal(0, LiteralKind.INT)), "$count(0);"),
            argumentSet("assignment of a local", assign(variable("total", VariableKind.LOCAL), variable("count", VariableKind.STATE)), "total$ = $count();"),
            argumentSet("call of a function whose result is not used", client("draw", variable("points", VariableKind.STATE)), "_x0($points());"),
            argumentSet("call of a widget whose result is not used", widget("zoom", literal(2, LiteralKind.INT)), "nonNull(widget$chart.get()).zoom(2);"),
            argumentSet("assignment of the result of a widget", assign(variable("image", VariableKind.STATE), widget("imageUri")),
                    "$image(nonNull(widget$chart.get()).imageUri() ?? null);"),
            argumentSet("function in an argument", client("draw", new HandlerExpression(null, List.of(variable("i", VariableKind.LOCAL)), new BlockExpression(List.of(), AT), AT), literal(1, LiteralKind.INT)), "_x0((i$) => {}, 1);"),
            argumentSet("assignment of the result of a function", assign(variable("error", VariableKind.STATE), client("read")), "$error(_x1() ?? null);"),
            argumentSet("increment of state", step(UnaryOperator.POSTFIX_INCREMENT, variable("count", VariableKind.STATE)), "$count($count() + 1);"),
            argumentSet("prefix decrement of state", step(UnaryOperator.PREFIX_DECREMENT, variable("count", VariableKind.STATE)), "$count($count() - 1);"),
            argumentSet("assignment of a bound field", assign(variable("value", VariableKind.BOUND), literal("", LiteralKind.STRING)), "p.value(\"\");"),
            argumentSet("increment of a bound field", step(UnaryOperator.POSTFIX_INCREMENT, variable("value", VariableKind.BOUND)), "p.value(p.value() + 1);"),
            argumentSet("compound assignment of a bound field",
                    assign(variable("value", VariableKind.BOUND), new BinaryExpression(variable("value", VariableKind.BOUND), BinaryOperator.ADD, variable("step", VariableKind.STATE), AT)),
                    "p.value(p.value() + $step());"),
            argumentSet("assignment of a component of a row item", assign(place(variable("task", VariableKind.LOOP_ITEM), "title"), literal("", LiteralKind.STRING)),
                    "task$.patch({ title: \"\" });"),
            argumentSet("increment of a component of a row item", step(UnaryOperator.PREFIX_INCREMENT, place(variable("task", VariableKind.REACTIVE_PROP), "count")),
                    "p.task().patch({ count: p.task().value().count + 1 });"),
            argumentSet("assignment of a nested component of a row item",
                    assign(place(variable("task", VariableKind.LOOP_ITEM), "meta", "author", "name"), variable("name", VariableKind.STATE)),
                    "task$.patch({ meta: { ...nonNull(task$.value().meta), author: { ...nonNull(nonNull(task$.value().meta).author), name: $name() } } });"),
            argumentSet("assignment of the whole row item", assign(place(variable("task", VariableKind.LOOP_ITEM)), variable("draft", VariableKind.STATE)),
                    "task$.replace($draft());"),
            argumentSet("increment of a local", step(UnaryOperator.PREFIX_INCREMENT, variable("i", VariableKind.LOCAL)), "i$ = i$ + 1;"),
            argumentSet("checked increment of state", step(UnaryOperator.POSTFIX_INCREMENT, new NonNull(variable("count", VariableKind.STATE))),
                    "$count(nonNull($count()) + 1);"),
            argumentSet("checked increment of a component of a row item",
                    step(UnaryOperator.PREFIX_INCREMENT, new NonNull(place(variable("task", VariableKind.REACTIVE_PROP), "count"))),
                    "p.task().patch({ count: nonNull(p.task().value().count) + 1 });"),
            argumentSet("checked decrement of a local", step(UnaryOperator.POSTFIX_DECREMENT, new NonNull(variable("i", VariableKind.LOCAL))),
                    "i$ = nonNull(i$) - 1;"),
            argumentSet("toggle", assign(variable("open", VariableKind.STATE), new UnaryExpression(UnaryOperator.NOT, variable("open", VariableKind.STATE), AT)), "$open(!$open());"),
            argumentSet("action", RefAction.remove(variable("task", VariableKind.LOOP_ITEM), AT), "task$.remove();"),
            argumentSet("value", read(variable("task", VariableKind.LOOP_ITEM), RefFacet.VALUE), "task$.value();"),
            argumentSet("clear the error of a handler", new ClearError(StatusOwner.handler("save"), AT), "status$save.clear();"),
            argumentSet("clear the error of a query", new ClearError(StatusOwner.query("found"), AT), "query$found.status.clear();"),
            argumentSet("refetch of a query", new QueryRefetch("found", AT), "query$found.refetch();")
    );

    @ParameterizedTest
    @FieldSource("statementArguments")
    void statement(Expression expression, String expected) {
        assertEquals(expected, expressions.statement(expression));
    }

    @Test
    void handler_runsItsStatementsInABatch() {
        var js = new JsWriter();
        var handler = new HandlerExpression(null, List.of(variable("event", VariableKind.EVENT)), new BlockExpression(List.of(
                step(UnaryOperator.POSTFIX_INCREMENT, variable("count", VariableKind.STATE)),
                assign(variable("text", VariableKind.STATE), literal("", LiteralKind.STRING))), AT), AT);

        expressions.statements().handler(js, "listen(e0, \"click\", ", handler, ", true);");

        assertEquals("""
                listen(e0, "click", (event$) => {
                  startBatch();
                  try {
                    $count($count() + 1);
                    $text("");
                  } finally {
                    endBatch();
                  }
                }, true);
                """, js.finish());
    }

    @Test
    void handlerWithAnExpressionBody_hasOneStatement_andNestedBlocksAreFlat() {
        var js = new JsWriter();
        var expressionBody = new HandlerExpression(null, List.of(), step(UnaryOperator.POSTFIX_DECREMENT, variable("count", VariableKind.STATE)), AT);
        var nested = new HandlerExpression(null, List.of(variable("a", VariableKind.LOCAL), variable("b", VariableKind.LOCAL)),
                new BlockExpression(List.of(new BlockExpression(List.of(assign(variable("count", VariableKind.STATE), variable("a", VariableKind.LOCAL))), AT)), AT), AT);

        expressions.statements().handler(js, "decrement: ", expressionBody, ",");
        expressions.statements().handler(js, "set: ", nested, ",");

        assertEquals("""
                decrement: () => {
                  startBatch();
                  try {
                    $count($count() - 1);
                  } finally {
                    endBatch();
                  }
                },
                set: (a$, b$) => {
                  startBatch();
                  try {
                    $count(a$);
                  } finally {
                    endBatch();
                  }
                },
                """, js.finish());
    }

    @Test
    void callOfAHandlerThatTheParentPassed_runsTheHandlerInPlace() {
        var js = new JsWriter();
        var increment = new HandlerExpression(null, List.of(variable("by", VariableKind.LOCAL)),
                assign(variable("count", VariableKind.STATE), variable("by", VariableKind.LOCAL)), AT);
        var handler = new HandlerExpression(null, List.of(), new CallbackCall(increment, List.of(literal(1, LiteralKind.INT)), AT), AT);

        expressions.statements().handler(js, "onClick: ", handler, ",");

        assertEquals("""
                onClick: () => {
                  startBatch();
                  try {
                    ((by$) => {
                      $count(by$);
                    })(1);
                  } finally {
                    endBatch();
                  }
                },
                """, js.finish());
    }

    @Test
    void helperThatReturnsAValue_isAnArrowFunctionCalledInPlace() {
        var js = new JsWriter();
        var sum = variable("sum", VariableKind.LOCAL);
        var total = new HandlerExpression(null, List.of(), new BlockExpression(List.of(
                new LocalDeclaration(sum, variable("count", VariableKind.STATE), AT),
                new IfStatement(compare(sum, BinaryOperator.GREATER, 10), new ReturnStatement(literal(10, LiteralKind.INT), AT), null, AT),
                new ReturnStatement(sum, AT)), AT), AT);
        var empty = new HandlerExpression(null, List.of(), new BlockExpression(List.of(), AT), AT);
        var handler = new HandlerExpression(null, List.of(), new BlockExpression(List.of(
                new LocalDeclaration(variable("t", VariableKind.LOCAL), new CallbackCall(total, List.of(), AT), AT),
                new CallbackCall(empty, List.of(), AT)), AT), AT);

        expressions.statements().handler(js, "onClick: ", handler, ",");

        assertEquals("""
                onClick: () => {
                  startBatch();
                  try {
                    let t$ = (() => {
                      let sum$ = $count();
                      if (sum$ > 10) {
                        return 10;
                      }
                      return sum$;
                    })();
                    (() => {})();
                  } finally {
                    endBatch();
                  }
                },
                """, js.finish());
    }

    @Test
    void handlerWithoutStatements_isOneLine_withoutABatch() {
        var js = new JsWriter();

        expressions.statements().handler(js, "onSave: ", new HandlerExpression(null, List.of(), new BlockExpression(List.of(), AT), AT), ",");

        assertEquals("onSave: () => {},\n", js.finish());
    }

    @Test
    void localsAndConditions_arePrintedAsInJava() {
        var js = new JsWriter();
        var step = variable("step", VariableKind.LOCAL);
        var count = variable("count", VariableKind.STATE);
        var handler = new HandlerExpression(null, List.of(), new BlockExpression(List.of(
                new LocalDeclaration(step, literal(2, LiteralKind.INT), AT),
                new LocalDeclaration(variable("label", VariableKind.LOCAL), null, AT),
                new IfStatement(compare(count, BinaryOperator.GREATER, 10), new ReturnStatement(AT),
                        new IfStatement(compare(count, BinaryOperator.LESS, 0),
                                new BlockExpression(List.of(assign(count, literal(0, LiteralKind.INT))), AT),
                                assign(count, step), AT), AT),
                new IfStatement(compare(count, BinaryOperator.EQUAL, 5), step(UnaryOperator.POSTFIX_INCREMENT, count), null, AT)), AT), AT);

        expressions.statements().handler(js, "onClick: ", handler, ",");

        assertEquals("""
                onClick: () => {
                  startBatch();
                  try {
                    let step$ = 2;
                    let label$;
                    if ($count() > 10) {
                      return;
                    } else if ($count() < 0) {
                      $count(0);
                    } else {
                      $count(step$);
                    }
                    if ($count() === 5) {
                      $count($count() + 1);
                    }
                  } finally {
                    endBatch();
                  }
                },
                """, js.finish());
    }

    @Test
    void tryWithOneClause_catchesItsTypes_andRethrowsTheRest() {
        var js = new JsWriter();
        var count = variable("count", VariableKind.STATE);
        var failure = variable("failure", VariableKind.LOCAL);
        var handler = new HandlerExpression(null, List.of(), new TryStatement(
                block(step(UnaryOperator.POSTFIX_INCREMENT, count)),
                List.of(new CatchClause(List.of("app.Invalid", "java.lang.IllegalStateException"), failure,
                        block(assign(variable("text", VariableKind.STATE), new MemberExpression("message", failure, AT))), AT)),
                block(assign(count, literal(0, LiteralKind.INT))), AT), AT);

        expressions.statements().handler(js, "onClick: ", handler, ",");

        assertEquals("""
                onClick: () => {
                  startBatch();
                  try {
                    try {
                      $count($count() + 1);
                    } catch (failure$) {
                      if (!caught(failure$, ["app.Invalid", "java.lang.IllegalStateException"])) throw failure$;
                      $text(failure$.message);
                    } finally {
                      $count(0);
                    }
                  } finally {
                    endBatch();
                  }
                },
                """, js.finish());
    }

    @Test
    void tryWithMoreClauses_triesThemInTheOrderOfTheSource() {
        var js = new JsWriter();
        var count = variable("count", VariableKind.STATE);
        var handler = new HandlerExpression(null, List.of(), new TryStatement(
                block(step(UnaryOperator.POSTFIX_INCREMENT, count)),
                List.of(new CatchClause(List.of("app.Invalid"), variable("invalid", VariableKind.LOCAL),
                                block(assign(count, literal(1, LiteralKind.INT))), AT),
                        new CatchClause(List.of("java.lang.Exception"), variable("failure", VariableKind.LOCAL),
                                block(assign(count, literal(2, LiteralKind.INT))), AT)),
                null, AT), AT);

        expressions.statements().handler(js, "onClick: ", handler, ",");

        assertEquals("""
                onClick: () => {
                  startBatch();
                  try {
                    try {
                      $count($count() + 1);
                    } catch (error) {
                      if (caught(error, ["app.Invalid"])) {
                        const invalid$ = error;
                        $count(1);
                      } else if (caught(error, ["java.lang.Exception"])) {
                        const failure$ = error;
                        $count(2);
                      } else {
                        throw error;
                      }
                    }
                  } finally {
                    endBatch();
                  }
                },
                """, js.finish());
    }

    @Test
    void tryWithoutAClause_hasOnlyTheFinallyBlock() {
        var js = new JsWriter();
        var count = variable("count", VariableKind.STATE);
        var handler = new HandlerExpression(null, List.of(), new TryStatement(
                block(step(UnaryOperator.POSTFIX_INCREMENT, count)), List.of(),
                block(assign(count, literal(0, LiteralKind.INT))), AT), AT);

        expressions.statements().handler(js, "onClick: ", handler, ",");

        assertEquals("""
                onClick: () => {
                  startBatch();
                  try {
                    try {
                      $count($count() + 1);
                    } finally {
                      $count(0);
                    }
                  } finally {
                    endBatch();
                  }
                },
                """, js.finish());
    }

    private static ClientCall client(String name, Expression... arguments) {
        return new ClientCall(new JsExport("acme/charts.js", name), List.of(arguments), AT);
    }

    private static WidgetCall widget(String method, Expression... arguments) {
        return new WidgetCall(new NonNull(new WidgetRead("chart", AT)), method, List.of(arguments), AT);
    }

    @Test
    void functions_getOneDeclarationEach_andTheSameNameGetsANumber() {
        var x = new VariableExpression("x", VariableKind.LOCAL, AT);
        var inner = new FunctionCall("app.Format", "sign", true,
                new FunctionBody(List.of(), block(new ReturnStatement(new SharedConstant("app.Format", "SIGN", AT), AT)), new Position(1, 1)), List.of(), AT);
        var outer = new FunctionCall("app.Format", "money", true,
                new FunctionBody(List.of(x), block(new ReturnStatement(inner, AT)), new Position(2, 1)), List.of(literal(2, LiteralKind.INT)), AT);
        var other = new FunctionCall("lib.Format", "money", true,
                new FunctionBody(List.of(x), block(new ReturnStatement(x, AT)), new Position(2, 1)), List.of(outer), AT);
        var js = new JsWriter();

        assertEquals("Format$money(u, 2)", expressions.value(outer));
        assertEquals("Format$money$2(Format$money(u, 2))", expressions.value(other));
        expressions.functions(js);

        assertEquals("""
                const Format$money = (u, x$) => {
                  return Format$sign(u);
                };
                const Format$money$2 = (x$) => {
                  return x$;
                };
                const Format$sign = (u) => {
                  return u.constant("app.Format#SIGN");
                };
                """, js.text());
    }

    @Test
    void callOfAMethod_callsItsFunction() {
        var method = new FunctionBody(List.of(), block(new ReturnStatement(literal(1, LiteralKind.INT), AT)), AT);
        var call = new ComponentMethodCall("total", method, List.of(literal(2, LiteralKind.INT)), AT);
        var js = new JsWriter();
        var expressions = new JsExpressions(new Imports(RuntimeFixture.MANIFEST, FUNCTIONS));
        expressions.method(js, call);

        assertEquals("method$total(2)", expressions.value(call));
        assertEquals("""
                const method$total = () => {
                  return 1;
                };
                """, js.text());
    }

    private static IsomorphicCall isomorphic(String name, Expression... arguments) {
        return new IsomorphicCall(new JsExport("acme/forms.js", name), "app.Forms", name, List.of(arguments), AT);
    }

    private static BlockExpression block(Expression... statements) {
        return new BlockExpression(List.of(statements), AT);
    }

    private static BinaryExpression compare(Expression left, BinaryOperator operator, int right) {
        return new BinaryExpression(left, operator, literal(right, LiteralKind.INT), AT);
    }

    private static AssignmentExpression assign(Expression over, Expression value) {
        return new AssignmentExpression(over, value, AT);
    }

    private static UnaryExpression step(UnaryOperator operator, Expression operand) {
        return new UnaryExpression(operator, operand, AT);
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression literal(Object value, LiteralKind kind) {
        return new LiteralExpression(value, kind, AT);
    }

    private static ArithmeticResult float32(Expression value) {
        return new ArithmeticResult(NumericType.FLOAT, value);
    }

    private static ArithmeticResult int32(Expression value) {
        return new ArithmeticResult(NumericType.INT, value);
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

    @Test
    void signalOfAComponentOfARowItem_isAPlaceThatTheRuntimeMakesFromTheItemAndThePath() {
        assertEquals("itemPlace(task$, \"meta\", \"note\")", expressions.signal(place(variable("task", VariableKind.LOOP_ITEM), "meta", "note")));
        assertEquals("itemPlace(p.task)", expressions.signal(place(variable("task", VariableKind.PROP))));
    }

    private static ItemPlace place(Expression ref, String... path) {
        return new ItemPlace(ref, List.of(path), AT);
    }

    private static RefRead read(Expression ref, RefFacet facet) {
        return new RefRead(ref, facet, AT);
    }

    private static MemberExpression nums(Expression item) {
        return new MemberExpression("nums", read(item, RefFacet.VALUE), AT);
    }
}
