package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.ListQuery;

import java.util.List;
import java.util.Set;

public record ListPlan(
        BoundaryId id,
        Expression source,
        String itemName,
        String itemType,
        ListKey key,
        Set<String> itemReads,
        UnitPlan row,
        UnitPlan empty
) implements PlanNode {

    public ListPlan {
        itemReads = Set.copyOf(itemReads);

        if (row.kind() != UnitKind.ITEM) {
            throw new IllegalArgumentException("The row of a list is a unit of kind ITEM, but is is " + row.kind());
        }
        if (empty != null && empty.kind() != UnitKind.EMPTY) {
            throw new IllegalArgumentException("The empty view of a list is a unit of kind EMPTY, but it is " + empty.kind());
        }
    }

    public Expression root() {
        return source instanceof ListQuery query ? query.root() : source;
    }

    public List<ListStage> stages() {
        return source instanceof ListQuery query ? query.stages() : List.of();
    }

    public boolean hasEmpty() {
        return empty != null;
    }

    public boolean reads(RefFacet facet) {
        return itemReads.contains(facet.dependency());
    }

    public boolean tracksPosition() {
        return reads(RefFacet.INDEX);
    }

    public boolean reactive() {
        return source.isReactive();
    }
}
