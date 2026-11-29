package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.*;

public final class CycleStage {
    private final Closure closure;
    private final Diagnostics diagnostics;

    private final Set<String> done = new HashSet<>();
    private final List<String> path = new ArrayList<>();
    private final List<Frame> uses = new ArrayList<>();
    private boolean found;

    private CycleStage(Closure closure, Diagnostics diagnostics) {
        this.closure = closure;
        this.diagnostics = diagnostics;
    }

    public static boolean check(Closure closure, Diagnostics diagnostics) {
        var stage = new CycleStage(closure, diagnostics);
        for (var name : closure.units().keySet()) {
            stage.visit(name);
        }

        return !stage.found;
    }

    private void visit(String name) {
        var unit = closure.units().get(name);
        if (unit == null || done.contains(name)) return;

        path.add(name);
        var targets = new HashSet<String>();
        for (var reference : references(Units.viewOf(unit))) {
            var target = reference.qualifiedName();
            if (!targets.add(target)) continue;

            var use = Units.frameOf(unit, reference.position());
            var start = path.indexOf(target);
            if (start >= 0) {
                report(target, start, use);
            } else {
                uses.add(use);
                visit(target);
                uses.removeLast();
            }
            path.removeLast();
            done.add(name);
        }
    }

    private void report(String name, int start, Frame use) {
        var cycle = new ArrayList<>(path.subList(start, path.size()));
        cycle.add(name);
        var trail = new ArrayList<Frame>();
        trail.add(use);
        for (int i = uses.size() - 1; i >= start; i--) {
            trail.add(uses.get(i));
        }

        found = true;
        diagnostics.error(ErrorCode.LINK_COMPONENT_CYCLE, List.of(name, String.join(" -> ", cycle)), trail);
    }

    private static List<ComponentReference> references(Expression view) {
        var references = new ArrayList<ComponentReference>();
        var pending = new ArrayDeque<Expression>();
        pending.push(view);
        while (!pending.isEmpty()) {
            var node = pending.pop();
            if (node instanceof ComponentReference reference) {
                references.add(reference);
            }

            var children = Children.of(node);
            for (int i = children.size() - 1; i >= 0; i--) {
                pending.push(children.get(i));
            }
        }

        return references;
    }
}
