package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.Expression;

import java.util.*;

public class ClosureStage {
    private final UnitSource source;
    private final Map<String, Unit> units = new LinkedHashMap<>();
    private final Map<String, Lookup> lookups = new HashMap<>();
    private final List<Problem> problems = new ArrayList<>();

    private ClosureStage(UnitSource source) {
        this.source = source;
    }

    static Closure of(String root, UnitSource source) {
        var stage = new ClosureStage(source)
                .enter(root, null);

        return new Closure(stage.units, stage.problems);
    }

    private ClosureStage enter(String name, Referrer from) {
        if (units.containsKey(name)) return this;

        switch (lookups.computeIfAbsent(name, source::find)) {
            case Lookup.Found found -> visit(name, found.unit());
            case Lookup.Missing ignored -> report(ErrorCode.LINK_UNIT_MISSING, List.of(name), from);
            case Lookup.Broken broken -> report(ErrorCode.LINK_UNIT_FORMAT, List.of(name, broken.reason()), from);
        }

        return this;
    }

    private void visit(String name, Unit unit) {
        units.put(name, unit);
        
        var pending = new ArrayDeque<Expression>();
        pending.push(viewOf(unit));
        while (!pending.isEmpty()) {
            var node = pending.pop();
            if (node instanceof ComponentReference reference) 
                enter(reference.qualifiedName(), new Referrer(unit, reference));
            
            var children = Children.of(node);
            for (int i = children.size() - 1; i >= 0; i--) pending.push(children.get(i));
        }
    }

    private Expression viewOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().view();
        };
    }

    private void report(ErrorCode code, List<String> args, Referrer from) {
        var trail = from == null ? List.<Frame>of() : List.of(from.frame());

        problems.add(new Problem(code, args, Severity.ERROR, trail));
    }

}
