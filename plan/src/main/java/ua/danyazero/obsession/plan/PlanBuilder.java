package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

public final class PlanBuilder {

    private PlanBuilder() { }

    public static UnitPlan componentPlan(String qualifiedName, Expression view) {
        var nodes = UnitWriter.of(qualifiedName).nodes(List.of(view));

        return new UnitPlan(qualifiedName, UnitKind.COMPONENT, nodes);
    }

}
