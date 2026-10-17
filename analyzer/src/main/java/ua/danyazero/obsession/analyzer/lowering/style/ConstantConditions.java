package ua.danyazero.obsession.analyzer.lowering.style;

import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.ParenthesisExpression;
import ua.danyazero.obsession.blueprint.expression.UnaryExpression;

final class ConstantConditions {

    private ConstantConditions() {
    }

    static Expression choose(Expression condition, Expression whenTrue, Expression whenFalse) {
        return switch (valueOf(condition)) {
            case TRUE -> whenTrue;
            case FALSE -> whenFalse;
            case UNKNOWN -> new ConditionExpression(condition, whenTrue, whenFalse, condition.position());
        };
    }

    static boolean isConstant(Expression condition) {
        return valueOf(condition) != Known.UNKNOWN;
    }

    private static Known valueOf(Expression condition) {
        return switch (condition) {
            case ParenthesisExpression parenthesis -> valueOf(parenthesis.expression());
            case UnaryExpression unary when unary.operator() == UnaryOperator.NOT -> not(valueOf(unary.operand()));
            case BinaryExpression binary -> valueOf(binary);
            case LiteralExpression literal when literal.value() instanceof Boolean constant -> known(constant);
            default -> Known.UNKNOWN;
        };
    }

    private static Known valueOf(BinaryExpression binary) {
        return switch (binary.kind()) {
            case AND -> and(valueOf(binary.left()), valueOf(binary.right()));
            case OR -> or(valueOf(binary.left()), valueOf(binary.right()));
            case EQUAL -> sameConstant(binary);
            case NOT_EQUAL -> not(sameConstant(binary));
            default -> Known.UNKNOWN;
        };
    }

    private static Known and(Known left, Known right) {
        if (left == Known.FALSE || right == Known.FALSE) return Known.FALSE;

        return left == Known.TRUE && right == Known.TRUE ? Known.TRUE : Known.UNKNOWN;
    }

    private static Known or(Known left, Known right) {
        if (left == Known.TRUE || right == Known.TRUE) return Known.TRUE;

        return left == Known.FALSE && right == Known.FALSE ? Known.FALSE : Known.UNKNOWN;
    }

    private static Known not(Known value) {
        return switch (value) {
            case TRUE -> Known.FALSE;
            case FALSE -> Known.TRUE;
            case UNKNOWN -> Known.UNKNOWN;
        };
    }

    private static Known sameConstant(BinaryExpression comparison) {
        if (comparison.left() instanceof EnumConstantExpression left
            && comparison.right() instanceof EnumConstantExpression right) {
            return known(left.qualifiedName().equals(right.qualifiedName()) && left.constant().equals(right.constant()));
        }
        if (comparison.left() instanceof LiteralExpression left && left.value() instanceof Boolean
            && comparison.right() instanceof LiteralExpression right && right.value() instanceof Boolean) {
            return known(left.value().equals(right.value()));
        }

        return Known.UNKNOWN;
    }

    private static Known known(boolean value) {
        return value ? Known.TRUE : Known.FALSE;
    }

    private enum Known {
        TRUE, FALSE, UNKNOWN
    }

}