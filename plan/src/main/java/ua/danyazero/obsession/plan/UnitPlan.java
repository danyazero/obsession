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
        if (kind == UnitKind.ITEM && !(roots.size() == 1 && isRow(roots.getFirst()))) {
            throw new IllegalArgumentException("A row has exactly one root, an element or a component, but a row of " + owner + " has " + roots);
        }
    }

    private static boolean isRow(PlanNode root) {
        return root instanceof ElementPlan || root instanceof RowComponent;
    }
}
