package ua.danyazero.obsession.plan;

import java.util.List;

public record RowComponent(
        String qualifiedName,
        List<ArgumentPlan> arguments
) implements PlanNode {

    public RowComponent {
        arguments = List.copyOf(arguments);
    }
}
