package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.plan.UnitPlan;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record LinkResult(
        String root,
        Expression head,
        Map<String, Unit> units,
        Map<String, String> ids,
        Map<String, Expression> views,
        Map<String, UnitPlan> plans,
        List<Problem> problems
) {

    public LinkResult {
        units = Collections.unmodifiableMap(new LinkedHashMap<>(units));
        ids = Collections.unmodifiableMap(new LinkedHashMap<>(ids));
        views = Collections.unmodifiableMap(new LinkedHashMap<>(views));
        plans = Collections.unmodifiableMap(new LinkedHashMap<>(plans));
        problems = List.copyOf(problems);
    }

    public Unit unitOf(String qualifiedName) {
        return units.get(qualifiedName);
    }

    public String idOf(String qualifiedName) {
        return ids.get(qualifiedName);
    }

    public Expression viewOf(String qualifiedName) {
        return views.get(qualifiedName);
    }

    public UnitPlan planOf(String qualifiedName) {
        return plans.get(qualifiedName);
    }

    public boolean hasErrors() {
        return problems.stream().anyMatch(it -> it.severity() == Severity.ERROR);
    }

}
