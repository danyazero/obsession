package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

public record TextPlan(Expression value, int id) implements PlanNode {

    public boolean isStatic() {
        return value instanceof LiteralExpression;
    }

    public boolean hasBoundary() {
        return id != NONE;
    }
}
