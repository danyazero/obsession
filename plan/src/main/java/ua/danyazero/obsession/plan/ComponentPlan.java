package ua.danyazero.obsession.plan;

import java.util.List;

public record ComponentPlan(
        String qualifiedName,
        BoundaryId id,
        List<ContentPlan> contents
) implements PlanNode {

    public ComponentPlan {
        contents = List.copyOf(contents);
    }
}
