package ua.danyazero.obsession.plan;

import java.util.List;

public record UnitPlan(
        String owner,
        UnitKind kind,
        List<LocalPlan> locals,
        List<PlanNode> roots
) {

    public UnitPlan(String owner, UnitKind kind, List<PlanNode> roots) {
        this(owner, kind, List.of(), roots);
    }

    public UnitPlan {
        locals = List.copyOf(locals);
        roots = List.copyOf(roots);
        if (kind == UnitKind.COMPONENT && roots.size() != 1) {
            throw new IllegalArgumentException("A component has exactly one root, but " + owner + " has " + roots.size());
        }
        if (kind == UnitKind.ITEM && !(roots.size() == 1 && isRow(roots.getFirst()))) {
            throw new IllegalArgumentException("A row has exactly one root, an element or a component, but a row of " + owner + " has " + roots);
        }
        if (kind == UnitKind.BRANCH && !(roots.isEmpty() || (roots.size() == 1 && isBranch(roots.getFirst())))) {
            throw new IllegalArgumentException("A branch has no root or one root, an element, a component, a slot, a condition or a list, but a branch of " + owner + " has " + roots);
        }
    }

    private boolean isBranch(PlanNode root) {
        return root instanceof ElementPlan || root instanceof ComponentPlan
                || root instanceof SlotPlan || root instanceof ShowPlan || root instanceof ListPlan;
    }

    private static boolean isRow(PlanNode root) {
        return root instanceof ElementPlan || root instanceof RowComponent;
    }
}
