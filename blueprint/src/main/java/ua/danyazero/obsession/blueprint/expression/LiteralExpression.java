package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record LiteralExpression(
        Object value,
        LiteralKind kind,
        Position position
) implements Expression {

    public static final LiteralExpression NULL = new LiteralExpression(null, LiteralKind.NULL, Position.NONE);

    public LiteralExpression {
        value = switch (kind) {
            case INT -> ((Number) value).intValue();
            case LONG -> ((Number) value).longValue();
            case FLOAT -> value instanceof String text
                ? Float.parseFloat(text) : ((Number) value).floatValue();
            case DOUBLE -> value instanceof String text
                ? Double.parseDouble(text) : ((Number) value).doubleValue();
            default -> value;
        };
    }

    public static LiteralExpression defaultOf(TypeRef type) {
        return switch (type) {
            case TypeRef.Primitive(var kind) -> switch (kind) {
                case BOOLEAN -> new LiteralExpression(false, LiteralKind.BOOLEAN, Position.NONE);
                case CHAR -> new LiteralExpression("\0", LiteralKind.CHAR, Position.NONE);
                case BYTE, SHORT, INT, LONG, FLOAT, DOUBLE -> new LiteralExpression(0, LiteralKind.INT, Position.NONE);
            };
            case TypeRef.Declared ignored -> NULL;
            case TypeRef.Array ignored -> NULL;
            case TypeRef.Wildcard ignored -> throw notAFieldType(type);
            case TypeRef.Null ignored -> throw notAFieldType(type);
        };
    }

    public static boolean isNull(Expression expression) {
        return switch (expression) {
            case LiteralExpression literal -> literal.kind() == LiteralKind.NULL;
            case ParenthesisExpression parenthesis -> isNull(parenthesis.expression());
            case null, default -> false;
        };
    }

    private static IllegalArgumentException notAFieldType(TypeRef type) {
        return new IllegalArgumentException("A field cannot have the type " + type.text());
    }
}
