package ua.danyazero.obsession.plan;

import java.util.List;

public record ComponentPlan(
        String qualifiedName,
        BoundaryId id,
        List<ArgumentPlan> arguments
) implements PlanNode {

    public ComponentPlan {
        arguments = List.copyOf(arguments);
    }
}
