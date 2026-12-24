package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;

public record LiteralExpression(
        Object value,
        LiteralKind kind,
        Position position
) implements Expression {
    public LiteralExpression {
        value = switch (kind) {
            case INT -> ((Number) value).intValue();
            case LONG -> ((Number) value).longValue();
            case DOUBLE -> value instanceof String text
                ? Double.parseDouble(text) : ((Number) value).doubleValue();
            default -> value;
        };
    }

    public static boolean isNull(Expression expression) {
        return switch (expression) {
            case LiteralExpression literal -> literal.kind() == LiteralKind.NULL;
            case ParenthesisExpression parenthesis -> isNull(parenthesis.expression());
            case null, default -> false;
        };
    }
}
