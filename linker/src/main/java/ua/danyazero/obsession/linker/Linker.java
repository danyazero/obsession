package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;
import ua.danyazero.obsession.linker.id.IdStage;
import ua.danyazero.obsession.linker.inline.InlineStage;
import ua.danyazero.obsession.plan.PlanBuilder;
import ua.danyazero.obsession.plan.UnitPlan;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Linker {

    private Linker() { }

    public static LinkResult link(String root, UnitLookup source) {
        var diagnostics = new Diagnostics();
        var closure = ClosureStage.of(root, source, diagnostics);
        var ids = IdStage.of(closure, diagnostics);
        var inlined = InlineStage.of(root, closure, diagnostics);
        var plans = diagnostics.hasErrors() ? Map.<String, UnitPlan>of() : plansOf(inlined.views());

        return new LinkResult(
                root, ids.byName(), inlined.views(),
                plans, diagnostics.problems()
        );
    }

    private static Map<String, UnitPlan> plansOf(Map<String, Expression> views) {
        var plans = new LinkedHashMap<String, UnitPlan>();

        for (var view : views.entrySet()) {
            var plan = PlanBuilder.componentPlan(view.getKey(), view.getValue());
            plans.put(view.getKey(), plan);
        }

        return plans;
    }
}
