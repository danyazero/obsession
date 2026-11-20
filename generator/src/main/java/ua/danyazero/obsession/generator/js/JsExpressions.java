package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.generator.names.JsNames;

import java.util.List;
import java.util.stream.Collectors;

public class JsExpressions {

    public String value(Expression expression) {
        return switch (expression) {
            case VariableExpression variable -> variable(variable);
            case LiteralExpression literal -> literal(literal);
            case EnumConstantExpression constant -> JsWriter.string(constant.constant());
            case BinaryExpression binary -> binary(binary);
            case UnaryExpression unary -> unary(unary);
            case ConditionExpression condition -> condition(condition);
            case ParenthesisExpression parenthesis -> parenthesis(parenthesis);
            case TruncatingDivide divide -> divide(divide);
            case JavaDouble value -> javaDouble(value);
            case MemberExpression member -> member(member);
            case RecordValue record -> record(record);
            case RecordPatch patch -> recordPatch(patch);
            case RefRead read -> refRead(read);
            case ListQuery query -> listQuery(query);
            case ListSize size -> listSize(size);

            case AssignmentExpression it -> throw handler(it);
            case RefAction it -> throw handler(it);
            case ListAdd it -> throw handler(it);
            case ListReload it -> throw handler(it);
            case HandlerExpression it -> throw handler(it);
            case BlockExpression it -> throw handler(it);

            case ElementNode it -> throw markup(it);
            case TextNode it -> throw markup(it);
            case Attribute it -> throw markup(it);
            case StyleVariable it -> throw markup(it);
            case EventAttribute it -> throw markup(it);
            case EachNode it -> throw markup(it);
            case ComponentReference it -> throw markup(it);
            case SlotExpression it -> throw markup(it);
            case ErrorExpression ignored -> throw new IllegalArgumentException("The input has an error expression, but the linker must not give one to the generator");
        };
    }

    private String variable(VariableExpression variable) {
        return switch (variable.kind()) {
            case STATE -> JsNames.state(variable.name()) + "()";
            case REACTIVE_PROP -> "p." + variable.name() + "()";
            case PROP -> "p." + variable.name();
            case LOCAL, EVENT, LOOP_ITEM -> JsNames.local(variable.name());
            case FIELD -> throw new IllegalArgumentException("The browser cannot read the field '" + variable.name() + "', because it is not state and not a prop");
        };
    }

    private String literal(LiteralExpression literal) {
        var value = literal.value();
        return switch (literal.kind()) {
            case NULL -> "null";
            case BOOLEAN, INT, LONG -> String.valueOf(value);
            case DOUBLE -> doubleLiteral((Double) value);
            case STRING -> JsWriter.string(String.valueOf(value));
        };
    }

    private String binary(BinaryExpression binary) {
        var operator = switch (binary.kind()) {
            case EQUAL -> "===";
            case NOT_EQUAL -> "!==";
            default -> binary.kind().symbol();
        };

        return value(binary.left()) + " " + operator + " " + value(binary.right());
    }

    private String unary(UnaryExpression unary) {
        return switch (unary.operator()) {
            case NOT -> "!" + value(unary.operand());
            case NEGATE -> {
                var operand = value(unary.operand());
                yield operand.startsWith("-") ? "- " + operand : "-" + operand;
            }
            case PREFIX_INCREMENT, PREFIX_DECREMENT,
                 POSTFIX_INCREMENT, POSTFIX_DECREMENT -> throw handler(unary);
        };
    }

    private String condition(ConditionExpression condition) {
        return value(condition.condition()) + " ? " + value(condition.left()) + " : " + value(condition.right());
    }

    private String parenthesis(ParenthesisExpression parenthesis) {
        return "(" + value(parenthesis.expression()) + ")";
    }

    private String divide(TruncatingDivide divide) {
        return "Math.trunc(" + value(divide.left()) + " / " + value(divide.right()) + ")";
    }

    private String javaDouble(JavaDouble number) {
        return runtime("fd") + "(" + value(number.value()) + ")";
    }

    private String member(MemberExpression member) {
        return value(member.of().parenthesized()) + "." + member.member();
    }

    private String record(RecordValue record) {
        return fields("{ ", record.fields());
    }

    private String recordPatch(RecordPatch patch) {
        return fields("{ ..." + value(patch.base()) + ", ", patch.changes());
    }

    private String refRead(RefRead read) {
        var ref = value(read.ref());
        return switch (read.facet()) {
            case VALUE -> ref + ".value()";
            case PENDING -> ref + ".pending()";
            case ERROR -> ref + ".error()";
            case INDEX -> ref + ".index()";
            case FIRST -> ref + ".first()";
            case LAST -> ref + ".last()";
        };
    }

    private String listQuery(ListQuery query) {
        return query.stages().stream()
                .map(this::stage)
                .collect(Collectors.joining(", ", runtime("q") + "(" + value(query.root()) + ", [", "])"));
    }

    private String listSize(ListSize size) {
        return value(size.list()) + ".length";
    }

    private String stage(ListStage listStage) {
        return switch (listStage) {
            case ListStage.Where where -> runtime("where") + "((" + JsNames.local(where.item().name()) + ") => " + value(where.predicate()) + ")";
            case ListStage.SortedBy sorted -> runtime("sortedBy") + "(" + JsWriter.string(sorted.field()) + ")";
            case ListStage.Reversed ignored -> runtime("reversed");
        };
    }

    private String fields(String head, List<FieldValue> fields) {
        if (fields.isEmpty()) return "{}";

        return fields.stream()
                .map(it -> it.field() + ": " + value(it.value()))
                .collect(Collectors.joining(", ", head, " }"));
    }

    private String doubleLiteral(Double value) {
        if (Double.isNaN(value)) return "NaN";
        if (Double.isInfinite(value)) {
            return value > 0
                    ? "Infinity"
                    : "-Infinity";
        }

        return Double.toString(value);
    }

    private String runtime(String alias) {
        return JsNames.runtime(alias);
    }

    private static IllegalArgumentException handler(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is not a value, and the handler pointer prints it: " + expression);
    }

    private static IllegalArgumentException markup(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is markup, and the unit printer prints it, not the expression printer: " + expression);
    }
}
