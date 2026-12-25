package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.expression.CallbackReference;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;

public record CallbackCheck(Expression handler) implements Op {

    public static boolean isNeeded(Expression handler) {
        return switch (handler) {
            case CallbackReference ignored -> true;
            case ConditionExpression choice -> isNeeded(choice.left()) || isNeeded(choice.right());
            default -> false;
        };
    }
}
