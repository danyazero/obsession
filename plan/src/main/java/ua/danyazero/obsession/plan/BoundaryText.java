package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record BoundaryText(BoundaryId id, Expression value) implements PlanNode {

    public boolean reactive() {
        return value.isReactive();
    }
}