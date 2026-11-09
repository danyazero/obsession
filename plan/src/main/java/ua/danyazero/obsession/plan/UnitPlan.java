package ua.danyazero.obsession.plan;

import java.util.List;

public record UnitPlan(
        String owner,
        UnitKind kind,
        List<PlanNode> roots
) {

    public UnitPlan {
        roots = List.copyOf(roots);
        if (kind == UnitKind.COMPONENT && roots.size() != 1) {
            throw new IllegalArgumentException("A component has exactly one root, but " + owner + " has " + roots.size());
        }
    }
}
