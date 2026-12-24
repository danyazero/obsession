package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.ParenthesisExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record LocalPlan(String name, TypeRef type, Expression value) {

    public boolean isNullableList() {
        return type.isReactiveList() && canBeNull(value);
    }

    private static boolean canBeNull(Expression value) {
        return switch (value) {
            case VariableExpression variable -> switch (variable.kind()) {
                case PROP, REACTIVE_PROP, DERIVED -> true;
                case STATE, BOUND, FIELD, LOCAL, LOOP_ITEM, EVENT -> false;
            };
            case ParenthesisExpression parenthesis -> canBeNull(parenthesis.expression());
            case ConditionExpression condition -> canBeNull(condition.left()) || canBeNull(condition.right());
            default -> LiteralExpression.isNull(value);
        };
    }
}
