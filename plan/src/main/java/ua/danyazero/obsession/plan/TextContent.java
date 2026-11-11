package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record TextContent(
        String slot,
        BoundaryId id,
        Expression value
) implements ContentPlan {

    public boolean reactive() {
        return value.isReactive();
    }
}
