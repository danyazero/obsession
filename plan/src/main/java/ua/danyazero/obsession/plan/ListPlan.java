package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record ListPlan(
        BoundaryId id,
        Expression source,
        String itemName,
        String keyField,
        UnitPlan row,
        UnitPlan empty
) implements PlanNode {

    public ListPlan {
        if (row.kind() != UnitKind.ITEM) {
            throw new IllegalArgumentException("The row of a list is a unit of kind ITEM, but is is " + row.kind());
        }
        if (empty != null && empty.kind() != UnitKind.EMPTY) {
            throw new IllegalArgumentException("The empty view of a list is a unit of kind EMPTY, but it is " + empty.kind());
        }
    }

    public boolean hasEmpty() {
        return empty != null;
    }

    public boolean reactive() {
        return source.isReactive();
    }
}
