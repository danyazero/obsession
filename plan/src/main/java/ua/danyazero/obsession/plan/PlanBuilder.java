package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

public final class PlanBuilder {

    private PlanBuilder() { }

    public static UnitPlan componentPlan(String qualifiedName, Expression view) {
        var writer = UnitWriter.of(qualifiedName);

        return writer.unit(UnitKind.COMPONENT, writer.nodes(List.of(view)));
    }

}
