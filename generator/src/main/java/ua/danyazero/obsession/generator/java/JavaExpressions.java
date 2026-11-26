package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class JavaExpressions {

    private final JavaWriter java;

    public JavaExpressions(JavaWriter java) {
        this.java = java;
    }

    public String print(Expression expression) {
        return switch (expression) {
            case VariableExpression variable -> variable(variable);
            case LiteralExpression literal -> literal(literal);
            case EnumConstantExpression constant -> enumConstant(constant);
            case BinaryExpression binary -> binary(binary);
            case UnaryExpression unary -> unary(unary);
            case ConditionExpression condition -> condition(condition);
            case ParenthesisExpression parenthesis -> parenthesis(parenthesis);
            case TruncatingDivide divide -> divide(divide);
            case JavaDouble value -> javaDouble(value);
            case MemberExpression member -> member(member);
            case ListSize size -> listSize(size);
            case ListQuery query -> listQuery(query);
            case RefRead read -> refRead(read);
            case HandlerExpression handler -> handler(handler);
            case CallbackCall call -> throw handlerOnly(call);

            case AssignmentExpression it -> throw handlerOnly(it);
            case RefAction it -> throw handlerOnly(it);
            case ListAdd it -> throw handlerOnly(it);
            case ListReload it -> throw handlerOnly(it);
            case RecordPatch it -> throw handlerOnly(it);
            case RecordValue it -> throw handlerOnly(it);

            case ElementNode it -> throw markup(it);
            case TextNode it -> throw markup(it);
            case Attribute it -> throw markup(it);
            case StyleVariable it -> throw markup(it);
            case EventAttribute it -> throw markup(it);
            case EachNode it -> throw markup(it);
            case ComponentReference it -> throw markup(it);
            case SlotExpression it -> throw markup(it);
            case BlockExpression it -> throw markup(it);

            case ErrorExpression it -> throw new IllegalArgumentException("The input has an error expression, but the linker must not give one to the generator");
        };
    }

    private String variable(VariableExpression variable) {
        return switch (variable.kind()) {
            case STATE, PROP, REACTIVE_PROP, FIELD -> "self." + variable.name();
            case LOCAL, LOOP_ITEM -> variable.name();
            case EVENT -> throw handlerOnly(variable);
        };
    }

    private String literal(LiteralExpression literal) {
        var value = literal.value();
        return switch (literal.kind()) {
            case NULL -> "null";
            case BOOLEAN, INT -> String.valueOf(value);
            case LONG -> value + "L";
            case DOUBLE -> doubleLiteral((Double) value);
            case STRING -> JavaWriter.string(String.valueOf(value));
        };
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

    private String javaDouble(JavaDouble value) {
        return print(value.value());
    }

    private String member(MemberExpression member) {
        return print(member.of().parenthesized()) + "." + member.member() + "()";
    }

    private String listSize(ListSize size) {
        return print(size.list()) + ".size()";
    }

    private String listQuery(ListQuery query) {
        var out = new StringBuilder(print(query.root()));
        for (var stage : query.stages()) {
            switch (stage) {
                case ListStage.Where where -> out.append(".where(").append(where.item().name())
                            .append(" -> ").append(print(where.predicate())).append(")");
                case ListStage.SortedBy sorted -> out.append(".sortedBy(it$ -> it$.")
                        .append(sorted.field()).append("())");
                case ListStage.Reversed ignored -> out.append(".reversed()");
            }
        }

        return out.toString();
    }

    private String refRead(RefRead read) {
        var lootItem = read.ref() instanceof VariableExpression variable
                       && variable.kind() == VariableKind.LOOP_ITEM;
        var ref = print(read.ref());

        return switch (read.facet()) {
            case VALUE -> lootItem ? ref : ref + ".get()";
            case PENDING -> "false";
            case ERROR -> "null";
            case INDEX -> position(lootItem, ref, "index()");
            case FIRST -> position(lootItem, ref, "isFirst()");
            case LAST -> position(lootItem, ref, "isLast()");
        };
    }

    private String handler(HandlerExpression handler) {
        return IntStream.range(0, handler.parameters().size())
                .mapToObj(i -> "p" + i + "$")
                .collect(Collectors.joining(", ", "(", ") -> { }"));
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

    private String position(boolean lootItem, String ref, String method) {
        if (lootItem) {
            throw new IllegalArgumentException("The position of the loop item '" + ref + "' comes from the counter of its loop, and only the list renderer prints it");
        }

        return ref + "." + method;
    }

    private static IllegalArgumentException handlerOnly(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " occurs only in a handler, and a renderer does not print it: " + expression);
    }

    private static IllegalArgumentException markup(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is markup, and the markup program prints it, not the expression printer: " + expression);
    }
}
