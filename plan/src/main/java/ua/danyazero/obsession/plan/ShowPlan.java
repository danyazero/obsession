package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record ShowPlan(
        BoundaryId id,
        Expression condition,
        UnitPlan whenTrue,
        UnitPlan whenFalse
) implements PlanNode {

    public ShowPlan {
        if (whenTrue.kind() != UnitKind.BRANCH || whenFalse.kind() != UnitKind.BRANCH) {
            throw new IllegalArgumentException("The branches of a condition are units of kind BRANCH, but they are " + whenTrue.kind() + " and " + whenFalse.kind());
        }
    }

    public boolean reactive() {
        return condition.isReactive();
    }
}
