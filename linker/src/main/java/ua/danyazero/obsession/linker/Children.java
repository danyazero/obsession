package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

public class Children {

    private Children() { }

    static List<Expression> of(Expression node) {
        return switch (node) {
            case BinaryExpression it            -> List.of(it.left(), it.right());
            case TruncatingDivide it            -> List.of(it.left(), it.right());
            case JavaDouble it                  -> List.of(it.value());
            case AssignmentExpression it        -> List.of(it.over(), it.expression());
            case ConditionExpression it         -> List.of(it.condition(), it.left(), it.right());
            case ParenthesisExpression it       -> List.of(it.expression());
            case UnaryExpression it             -> List.of(it.operand());
            case MemberExpression it            -> List.of(it.of());
            case Attribute it                   -> List.of(it.value());
            case EventAttribute it              -> List.of(it.handler());
            case StyleVariable it               -> List.of(it.value());
            case TextNode it                    -> List.of(it.value());
            case HandlerExpression it           -> concat(it.parameters(), List.of(it.body()));
            case BlockExpression it             -> it.statements();
            case ElementNode it                 -> concat(it.attributes(), it.events(), it.styles(), it.children());
            case ComponentReference it          -> concat(values(it.props()), values(it.seeds()));
            case LiteralExpression ignored      -> List.of();
            case VariableExpression ignored     -> List.of();
            case EnumConstantExpression ignored -> List.of();
            case ErrorExpression ignored        -> List.of();
        };
    }

    private static List<Expression> values(List<FieldValue> fields) {
        return fields.stream().map(FieldValue::value).toList();
    }

    @SafeVarargs
    private static List<Expression> concat(List<? extends Expression>... parts) {
        return Arrays.stream(parts)
                .flatMap(Collection::stream)
                .collect(Collectors.toList());
    }

}
