package ua.danyazero.obsession.linker.closure;

import ua.danyazero.obsession.blueprint.LookupResult;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.linker.Children;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.*;

import static ua.danyazero.obsession.linker.Units.viewOf;

public class ClosureStage {
    private final UnitLookup source;
    private final Map<String, Unit> units = new LinkedHashMap<>();
    private final Map<String, LookupResult> lookups = new HashMap<>();
    private final Diagnostics diagnostics;

    private ClosureStage(UnitLookup source, Diagnostics diagnostics) {
        this.source = source;
        this.diagnostics = diagnostics;
    }

    public static Closure of(String root, UnitLookup source, Diagnostics diagnostics) {
        var stage = new ClosureStage(source, diagnostics)
                .enter(root, null);

        return new Closure(stage.units);
    }

    public static Closure ofView(Unit owner, Expression view, UnitLookup source, Diagnostics diagnostics) {
        var stage = new ClosureStage(source, diagnostics);
        stage.walk(owner, view);

        return new Closure(stage.units);
    }

    private ClosureStage enter(String name, Referrer from) {
        if (units.containsKey(name)) return this;

        switch (lookups.computeIfAbsent(name, source::find)) {
            case LookupResult.Found found -> visit(name, found.unit());
            case LookupResult.Missing ignored -> report(ErrorCode.LINK_UNIT_MISSING, List.of(name), from);
            case LookupResult.Broken broken -> report(ErrorCode.LINK_UNIT_FORMAT, List.of(name, broken.reason()), from);
        }

        return this;
    }

    private void visit(String name, Unit unit) {
        units.put(name, unit);
        walk(unit, viewOf(unit));
    }

    private void walk(Unit unit, Expression view) {
        var pending = new ArrayDeque<Expression>();
        pending.push(view);
        while (!pending.isEmpty()) {
            var node = pending.pop();
            if (node instanceof ComponentReference reference) 
                enter(reference.qualifiedName(), new Referrer(unit, reference));
            
            var children = Children.of(node);
            for (int i = children.size() - 1; i >= 0; i--) pending.push(children.get(i));
        }
    }

    private void report(ErrorCode code, List<String> args, Referrer from) {
        var trail = from == null ? List.<Frame>of() : List.of(from.frame());

        diagnostics.error(code, args, trail);
    }

}
