package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.ParenthesisExpression;

record Operand(Expression expression, Scope scope) {
    Operand parenthesized() {
        return isCompound() ? new Operand(new ParenthesisExpression(expression), scope) : this;
    }

    private boolean isCompound() {
        return expression instanceof BinaryExpression || expression instanceof ConditionExpression
               || expression instanceof AssignmentExpression;
    }
}
