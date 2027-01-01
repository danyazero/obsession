package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.generator.FieldAccess;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

public class JavaExpressions {

    private final JavaWriter java;
    private final FieldAccess fieldAccess;
    private final Map<String, Counter> counters = new HashMap<>();

    public JavaExpressions(JavaWriter java, FieldAccess fieldAccess) {
        this.fieldAccess = fieldAccess;
        this.java = java;
    }

    public String print(Expression expression) {
        return switch (expression) {
            case VariableExpression variable -> variable(variable);
            case LiteralExpression literal -> literal(literal);
            case EnumConstantExpression constant -> enumConstant(constant);
            case SharedConstant constant -> java.type(constant.owner()) + "." + constant.field();
            case BinaryExpression binary -> binary(binary);
            case UnaryExpression unary -> unary(unary);
            case ConditionExpression condition -> condition(condition);
            case ParenthesisExpression parenthesis -> parenthesis(parenthesis);
            case TruncatingDivide divide -> divide(divide);
            case IntegralRemainder remainder -> remainder(remainder);
            case JavaDouble value -> javaDouble(value);
            case JavaFloat value -> print(value.value());
            case NonNull check -> print(check.value());
            case NumericCast cast -> cast(cast);
            case ArithmeticResult result -> print(result.value());
            case MemberExpression member -> member(member);
            case StandardCall call -> standardCall(call);
            case IsomorphicCall call -> isomorphicCall(call);
            case ListSize size -> listSize(size);
            case ListSnapshot snapshot -> listSnapshot(snapshot);
            case ListQuery query -> listQuery(query);
            case ListSum sum -> listSum(sum);
            case RefRead read -> refRead(read);
            case ItemPlace place -> print(place.read());
            case HandlerExpression handler -> handler(handler);
            case ComponentMethodCall call -> methodCall(call);
            case FunctionCall call -> functionCall(call);
            case CallbackCall call -> throw handlerOnly(call);
            case CallbackReference reference -> reference(reference);
            case QueryData data -> field(data.query()) + ".data()";
            case StatusRead read when isOfQuery(read) -> queryStatus(read);
            case FailedWith read when isOfQuery(read) -> queryStatus("failedWith", read, read.exception());
            case DetailsOf details when isOfQuery(details) ->
                    queryStatus("<" + java.type(details.details()) + ">detailsOf", details, details.exception());
            case StatusRead read -> idle(read);
            case FailedWith ignored -> "false";
            case DetailsOf details -> "((" + java.type(details.details()) + ") null)";

            case AssignmentExpression it -> throw handlerOnly(it);
            case RefAction it -> throw handlerOnly(it);
            case ListAdd it -> throw handlerOnly(it);
            case ListClear it -> throw handlerOnly(it);
            case ListRemoveIf it -> throw handlerOnly(it);
            case RecordPatch it -> throw handlerOnly(it);
            case RecordValue it -> recordValue(it);
            case ListValue it -> listValue(it);
            case LocalDeclaration it -> throw handlerOnly(it);
            case IfStatement it -> throw handlerOnly(it);
            case ReturnStatement it -> throw handlerOnly(it);
            case TryStatement it -> throw handlerOnly(it);
            case ServerRun it -> throw handlerOnly(it);
            case ClearError it -> throw handlerOnly(it);
            case QueryRefetch it -> throw handlerOnly(it);
            case ClientCall it -> throw handlerOnly(it);
            case WidgetRead it -> throw handlerOnly(it);
            case WidgetCall it -> throw handlerOnly(it);

            case ElementNode it -> throw markup(it);
            case TextNode it -> throw markup(it);
            case HeadNode it -> throw markup(it);
            case Attribute it -> throw markup(it);
            case StyleVariable it -> throw markup(it);
            case EventAttribute it -> throw markup(it);
            case WidgetMount it -> throw markup(it);
            case EachNode it -> throw markup(it);
            case LetExpression it -> throw markup(it);
            case ComponentReference it -> throw markup(it);
            case SlotExpression it -> throw markup(it);
            case BlockExpression it -> throw markup(it);

            case ErrorExpression it -> throw new IllegalArgumentException("The input has an error expression, but the linker must not give one to the generator");
        };
    }

    public static String name(String name) {
        return name.indexOf('$') < 0 ? name + "$" : name;
    }

    public void count(VariableExpression item, String index, String items) {
        counters.put(item.name(), new Counter(index, items));
    }

    public void stopCounting(VariableExpression item) {
        counters.remove(item.name());
    }

    String field(String name) {
        return switch (fieldAccess) {
            case DIRECT -> "self." + name;
            case ACCESSOR -> "self." + name + "()";
        };
    }

    String argument(Expression value) {
        return value instanceof VariableExpression item && item.kind() == VariableKind.LOOP_ITEM
                ? "ctx.ref(" + variable(item) + ", " + counter(item).index() + ", " + counter(item).items() + ".size())"
                : print(value);
    }

    String checked(CallbackReference reference) {
        return java.type("java.util.Objects") + ".requireNonNull(" + print(reference.callback()) + ")";
    }

    private String reference(CallbackReference reference) {
        return LiteralExpression.isNull(reference.callback())
                ? checked(reference)
                : print(reference.callback()) + "::" + reference.method();
    }

    private String variable(VariableExpression variable) {
        return switch (variable.kind()) {
            case STATE, PROP, REACTIVE_PROP, BOUND, FIELD -> field(variable.name());
            case LOCAL, LOOP_ITEM -> name(variable.name());
            case EVENT -> throw handlerOnly(variable);
            case DERIVED -> name(variable.name());
        };
    }

    private String literal(LiteralExpression literal) {
        var value = literal.value();
        return switch (literal.kind()) {
            case NULL -> "null";
            case BOOLEAN, INT -> String.valueOf(value);
            case LONG -> value + "L";
            case FLOAT -> floatLiteral((Float) value);
            case DOUBLE -> doubleLiteral((Double) value);
            case CHAR -> "(char) " + (int) String.valueOf(value).charAt(0);
            case STRING -> JavaWriter.string(String.valueOf(value));
        };
    }

    private static String idle(StatusRead read) {
        return switch (read.facet()) {
            case PENDING, FAILED -> "false";
            case ERROR -> "((String) null)";
        };
    }

    private String queryStatus(StatusRead read) {
        var query = field(read.owner().name());

        return switch (read.facet()) {
            case PENDING -> "false";
            case FAILED -> queryStatus("isFailed", query);
            case ERROR -> queryStatus("errorOf", query);
        };
    }

    private String queryStatus(String function, StatusExpression read, String exception) {
        return queryStatus(function, field(read.owner().name()) + ", " + JavaWriter.string(exception));
    }

    private String queryStatus(String function, String arguments) {
        return java.type("ua.danyazero.obsession.runtime.QueryStatus") + "." + function + "(" + arguments + ")";
    }

    private String enumConstant(EnumConstantExpression constant) {
        return java.type(constant.qualifiedName()) + "." + constant.constant();
    }

    private String binary(BinaryExpression binary) {
        return print(binary.left()) + " " + binary.kind().symbol() + " " + print(binary.right());
    }

    private String unary(UnaryExpression unary) {
        return switch (unary.operator()) {
            case NOT -> "!" + print(unary.operand());
            case NEGATE -> {
                var operand = print(unary.operand());
                yield operand.startsWith("-") ? "- " + operand : "-" + operand;
            }
            case PREFIX_INCREMENT, PREFIX_DECREMENT, POSTFIX_INCREMENT, POSTFIX_DECREMENT -> throw handlerOnly(unary);
        };
    }

    private String condition(ConditionExpression condition) {
        return print(condition.condition()) + " ? " + print(condition.left()) + " : " + print(condition.right());
    }

    private String parenthesis(ParenthesisExpression parenthesis) {
        return "(" + print(parenthesis.expression()) + ")";
    }

    private String divide(TruncatingDivide divide) {
        return print(divide.left()) + " / " + print(divide.right());
    }

    private String remainder(IntegralRemainder remainder) {
        return print(remainder.left()) + " % " + print(remainder.right());
    }

    private String cast(NumericCast cast) {
        return "(" + cast.to().keyword() + ") " + print(cast.value().parenthesized());
    }

    private String javaDouble(JavaDouble value) {
        return print(value.value());
    }

    private String methodCall(ComponentMethodCall call) {
        return call.arguments().stream()
                .map(this::print)
                .collect(Collectors.joining(", ", "self." + call.name() + "(", ")"));
    }

    private String functionCall(FunctionCall call) {
        var owner = call.isStatic() ? java.type(call.owner()) : print(call.arguments().getFirst().parenthesized());

        return call.arguments().stream()
                .skip(call.isStatic() ? 0 : 1)
                .map(this::print)
                .collect(Collectors.joining(", ", owner + "." + call.name() + "(", ")"));
    }

    private String isomorphicCall(IsomorphicCall call) {
        return java.type(call.owner()) + "." + call.method() + call.arguments().stream()
                .map(this::print)
                .collect(Collectors.joining(", ", "(", ")"));
    }

    private String standardCall(StandardCall call) {
        return call.function().isStatic() ? staticCall(call) : instanceCall(call);
    }

    private String staticCall(StandardCall call) {
        return call.arguments().stream()
                .map(this::print)
                .collect(Collectors.joining(", ", java.type(call.function().owner().getName()) + "." + call.function().method() + "(", ")"));
    }

    private String instanceCall(StandardCall call) {
        var receiver = print(call.arguments().getFirst().parenthesized());
        var arguments = call.arguments().stream().skip(1).map(this::print).collect(Collectors.joining(", "));

        return switch (call.function()) {
            case STRING_LENGTH -> receiver + ".length()";
            case STRING_IS_EMPTY -> receiver + ".isEmpty()";
            case STRING_CONTAINS -> receiver + ".contains(" + arguments + ")";
            case STRING_STARTS_WITH -> receiver + ".startsWith(" + arguments + ")";
            case STRING_ENDS_WITH -> receiver + ".endsWith(" + arguments + ")";
            case STRING_SUBSTRING_FROM, STRING_SUBSTRING -> receiver + ".substring(" + arguments + ")";
            case STRING_TRIM -> receiver + ".trim()";
            case STRING_STRIP -> receiver + ".strip()";
            case STRING_IS_BLANK -> receiver + ".isBlank()";
            case STRING_TO_UPPER_CASE -> receiver + ".toUpperCase(java.util.Locale.ROOT)";
            case STRING_TO_LOWER_CASE -> receiver + ".toLowerCase(java.util.Locale.ROOT)";
            case STRING_EQUALS_IGNORE_CASE -> receiver + ".equalsIgnoreCase(" + arguments + ")";
            case STRING_EQUALS, INTEGER_EQUALS, LONG_EQUALS, DOUBLE_EQUALS, BOOLEAN_EQUALS, ENUM_EQUALS ->
                    receiver + ".equals(" + arguments + ")";
            case ENUM_NAME -> receiver + ".name()";
            default -> throw new IllegalArgumentException("A static method has no receiver, but the call is " + call);
        };
    }

    private String member(MemberExpression member) {
        return print(member.of().parenthesized()) + "." + member.member() + "()";
    }

    private String recordValue(RecordValue value) {
        return value.fields().stream()
                .map(it -> print(it.value()))
                .collect(Collectors.joining(", ", "new " + java.type(value.type()) + "(", ")"));
    }

    private String listSize(ListSize size) {
        return print(size.list()) + ".size()";
    }

    private String listSnapshot(ListSnapshot snapshot) {
        return print(snapshot.list()) + ".toList()";
    }

    private String listSum(ListSum sum) {
        var method = switch (sum.type()) {
            case INT -> ".sumOfInt(";
            case DOUBLE -> ".sumOfDouble(";
            case BYTE, SHORT, LONG, FLOAT -> throw notASum(sum);
        };

        return print(sum.list()) + method + name(sum.item().name()) + " -> " + print(sum.value()) + ")";
    }

    private String listQuery(ListQuery query) {
        var out = new StringBuilder(print(query.root()));
        for (var stage : query.stages()) {
            switch (stage) {
                case ListStage.Where where -> out.append(".where(").append(name(where.item().name()))
                            .append(" -> ").append(print(where.predicate())).append(")");
                case ListStage.SortedBy sorted -> out.append(".sortedBy($it -> $it.")
                        .append(sorted.field()).append("())");
                case ListStage.Reversed ignored -> out.append(".reversed()");
            }
        }

        return out.toString();
    }

    private String listValue(ListValue it) {
        return it.items().stream()
                .map(this::print)
                .collect(Collectors.joining(", ", java.type("ua.danyazero.obsession.api.list.ReactiveList") + ".of(", ")"));
    }

    private String refRead(RefRead read) {
        if (read.ref() instanceof VariableExpression item && item.kind() == VariableKind.LOOP_ITEM) {
            return itemRead(item, read.facet());
        }
        var ref = print(read.ref());

        return switch (read.facet()) {
            case VALUE -> ref + ".get()";
            case INDEX -> ref + ".index()";
            case FIRST -> ref + ".isFirst()";
            case LAST -> ref + ".isLast()";
        };
    }

    private String itemRead(VariableExpression item, RefFacet facet) {
        return switch (facet) {
            case VALUE -> variable(item);
            case INDEX -> counter(item).index();
            case FIRST -> "(" + counter(item).index() + " == 0)";
            case LAST -> "(" + counter(item).index() + " == " + counter(item).items() + ".size() - 1)";
        };
    }

    private String handler(HandlerExpression handler) {
        var cast = handler.type() == null ? "" : "(" + java.type(handler.type()) + ") ";

        return cast + java.type("ua.danyazero.obsession.runtime.Callbacks") + (returnsValue(handler.body()) ? "::unavailable" : "::none");
    }

    private String floatLiteral(Float value) {
        if (Float.isNaN(value)) return "Float.NaN";
        if (Float.isInfinite(value)) {
            return value > 0
                    ? "Float.POSITIVE_INFINITY"
                    : "Float.NEGATIVE_INFINITY";
        }

        return value + "f";
    }

    private String doubleLiteral(Double value) {
        if (Double.isNaN(value)) return "Double.NaN";
        if (Double.isInfinite(value)) {
            return value > 0
                    ? "Double.POSITIVE_INFINITY"
                    : "Double.NEGATIVE_INFINITY";
        }

        return Double.toString(value);
    }

    private Counter counter(VariableExpression item) {
        var counter = counters.get(item.name());
        if (counter == null) {
            throw new IllegalArgumentException("The position of the loop item '" + item.name() +"' comes from the counter of its loop, but no loop counts it");
        }

        return counter;
    }

    private static boolean isOfQuery(StatusExpression expression) {
        return expression.owner().kind() == StatusOwner.Kind.QUERY;
    }

    private static boolean returnsValue(Expression body) {
        return switch (body) {
            case ReturnStatement returned -> returned.value() != null;
            case BlockExpression block -> block.statements().stream().anyMatch(JavaExpressions::returnsValue);
            case IfStatement condition -> returnsValue(condition.then())
                                          || condition.otherwise() != null && returnsValue(condition.otherwise());
            case TryStatement attempt -> returnsValue(attempt.body())
                                         || attempt.catches().stream().anyMatch(it -> returnsValue(it.body()))
                                         || attempt.finallyBlock() != null && returnsValue(attempt.finallyBlock());
            default -> false;
        };
    }

    private static IllegalArgumentException notASum(ListSum sum) {
        return new IllegalArgumentException("A list sums an int or a double, and a renderer has no method to sum a " + sum.type().keyword() + ": " + sum);
    }

    private static IllegalArgumentException handlerOnly(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " occurs only in a handler, and a renderer does not print it: " + expression);
    }

    private static IllegalArgumentException markup(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is markup, and the markup program prints it, not the expression printer: " + expression);
    }
}
