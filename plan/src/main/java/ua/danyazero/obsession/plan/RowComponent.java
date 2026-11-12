package ua.danyazero.obsession.plan;

import java.util.List;

public record RowComponent(
        String qualifiedName,
        List<ContentPlan> contents
) implements PlanNode {

    public RowComponent {
        contents = List.copyOf(contents);
    }
}
