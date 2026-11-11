package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record FragmentContent(
        String slot,
        BoundaryId id,
        UnitPlan unit
) implements ContentPlan { }
