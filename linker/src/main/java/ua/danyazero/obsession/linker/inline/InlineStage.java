package ua.danyazero.obsession.linker.inline;

import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.linker.ExpressionMapper;
import ua.danyazero.obsession.linker.Units;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.*;
import java.util.stream.Collectors;

import static ua.danyazero.obsession.linker.Units.*;

public class InlineStage {

    private final Trail trail;
    private final Closure closure;
    private final Set<String> inlinable;
    private final Diagnostics diagnostics;

    private InlineStage(Closure closure, Set<String> inlinable, Diagnostics diagnostics) {
        this.closure = closure;
        this.inlinable = inlinable;
        this.trail = new Trail((unit, positon) -> frameOf(closure.units().get(unit), positon));
        this.diagnostics = diagnostics;
    }

    public static Inlined of(String root, Closure closure, Diagnostics diagnostics) {
        var inlinable = new HashSet<String>();

        for (var unit : closure.units().values()) {
            var reads = Units.fieldReadsOf(viewOf(unit));
            reportFields(unit, reads, diagnostics);

            if (!hasState(unit) && reads.isEmpty()) {
                inlinable.add(unit.qualifiedName());
            }
        }

        var stage = new InlineStage(closure, inlinable, diagnostics);
        var views = new LinkedHashMap<String, Expression>();

        for (var unit : closure.units().values()) {
            var isInlinable = inlinable.contains(unit.qualifiedName());
            if (unit.qualifiedName().equals(root) || !isInlinable) {
                views.put(unit.qualifiedName(), stage.boundary(unit));
            }
        }

        return new Inlined(views);
    }

    private Expression boundary(Unit unit) {
        trail.enter(unit.qualifiedName());
        try {
            return expand(viewOf(unit), null);
        } finally {
            trail.leave();
        }
    }

    private Expression expand(Expression node, Map<String, Expression> args) {

        return switch (node) {
            case ComponentReference reference -> place(reference, args);
            case VariableExpression variable when args != null && isProp(variable) -> substitute(variable, args);
            case SlotExpression slot when args != null -> args.getOrDefault(slot.name(), slot);
            default -> ExpressionMapper.map(node, child -> expand(child, args));
        };
    }

    private Expression substitute(VariableExpression read, Map<String, Expression> args) {
        var value = args.get(read.name());
        if (value == null) {
            diagnostics.error(
                    ErrorCode.LINK_INLINE_PROP_MISSING,
                    List.of(trail.current(), read.name()),
                    trail.framesAt(read.position())
            );
            return read;
        }

        return value.parenthesized();
    }

    private Expression place(ComponentReference reference, Map<String, Expression> args) {
        var arguments = reference.arguments().stream()
                .map(it -> new Argument(it.type(), expand(it.value(), args), it.targets()))
                .toList();
        var kept = new ComponentReference(reference.qualifiedName(), arguments, reference.position());

        var target = closure.units().get(reference.qualifiedName());
        if (target == null) return kept;

        var props = propsOf(kept);
        checkContent(reference, props.keySet(), target);

        if (!inlinable.contains(target.qualifiedName())) return kept;

        if (trail.contains(reference.qualifiedName())) {
            reportCycle(reference);
            return kept;
        }

        trail.enter(reference.qualifiedName(), reference.position());
        try {
            return expand(viewOf(target), props);
        } finally {
            trail.leave();
        }
    }

    private void checkContent(ComponentReference reference, Set<String> given, Unit target) {
        var reported = new HashSet<String>();

        for (var slot : Slots.in(viewOf(target))) {
            if (given.contains(slot.name()) || !reported.add(slot.name())) continue;

            diagnostics.error(
                    ErrorCode.LINK_SLOT_CONTENT_MISSING,
                    List.of(reference.qualifiedName(), slot.name()),
                    trail.framesAt(reference.position())
            );
        }
    }

    private static Map<String, Expression> propsOf(ComponentReference reference) {
        var props = new HashMap<String, Expression>();
        for (var argument : reference.arguments()) {
            for (var target : argument.targets()) {
                if (target instanceof Target.Prop(String field)) props.put(field, argument.value());
            }
        }

        return props;
    }

    private static void reportFields(Unit unit, List<VariableExpression> reads, Diagnostics diagnostics) {
        for (var read : reads) {
            diagnostics.error(
                    ErrorCode.LINK_FIELD_WITHOUT_STATE,
                    List.of(unit.qualifiedName(), read.name()),
                    List.of(frameOf(unit, read.position()))
            );
        }
    }

    private void reportCycle(ComponentReference reference) {
        var name = reference.qualifiedName();
        var path = new ArrayList<>(trail.pathFrom(name));
        path.add(name);

        diagnostics.error(
                ErrorCode.LINK_COMPONENT_CYCLE,
                List.of(reference.qualifiedName(), String.join(" -> ", path)),
                trail.framesAt(reference.position())
        );
    }

    private boolean isProp(VariableExpression variable) {
        return variable.kind() == VariableKind.PROP || variable.kind() == VariableKind.REACTIVE_PROP;
    }

}
