package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;
import ua.danyazero.obsession.linker.id.IdStage;
import ua.danyazero.obsession.linker.inline.InlineStage;
import ua.danyazero.obsession.linker.inline.Inlined;
import ua.danyazero.obsession.plan.CreatedComponents;
import ua.danyazero.obsession.plan.PlanBuilder;
import ua.danyazero.obsession.plan.UnitPlan;
import ua.danyazero.obsession.plan.UnsupportedNodeException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Linker {

    private Linker() { }

    public static LinkResult link(String root, UnitLookup source) {
        var diagnostics = new Diagnostics();
        var closure = ClosureStage.of(root, source, diagnostics);
        var ids = IdStage.of(closure, diagnostics);
        var inlined = CycleStage.check(closure, diagnostics)
                ? InlineStage.of(root, closure, diagnostics)
                : new Inlined(Map.of());
        var head = HeadStage.of(closure.units().get(root), source, diagnostics);
        var plans = diagnostics.hasErrors()
                ? Map.<String, UnitPlan>of()
                : plansOf(inlined.views(), diagnostics);
        reportLoadersInCreatedUnits(closure, plans, diagnostics);

        return new LinkResult(
                root, head, closure.units(), ids.byName(),
                inlined.views(), plans, diagnostics.problems()
        );
    }

    private static Map<String, UnitPlan> plansOf(Map<String, Expression> views, Diagnostics diagnostics) {
        if (diagnostics.hasErrors()) return Map.of();

        var plans = new LinkedHashMap<String, UnitPlan>();

        for (var view : views.entrySet()) {

            try {
                plans.put(view.getKey(), PlanBuilder.componentPlan(view.getKey(), view.getValue()));
            } catch (UnsupportedNodeException e) {
                diagnostics.error(ErrorCode.LINK_PLAN_UNSUPPORTED, List.of(e.owner(), e.node()), List.of());
            }
        }

        return diagnostics.hasErrors()
                ? Map.of()
                : plans;
    }

    private static void reportLoadersInCreatedUnits(Closure closure, Map<String, UnitPlan> plans, Diagnostics diagnostics) {
        for (var name : CreatedComponents.of(plans)) {
            if (Units.hasLoaders(closure.units().get(name))) {
                diagnostics.error(ErrorCode.LINK_LOADER_IN_CREATED_UNIT, List.of(name), List.of());
            }
        }
    }
}
