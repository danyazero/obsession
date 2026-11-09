package ua.danyazero.obsession.plan;

import java.util.List;

public record ComponentPlan(
        String qualifiedName,
        int id,
        List<ContentPlan> contents
) implements PlanNode {

    public ComponentPlan {
        contents = List.copyOf(contents);
    }
}
