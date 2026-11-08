package ua.danyazero.obsession.linker.inline;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.linker.ExpressionMapper;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.*;
import java.util.stream.Collectors;

import static ua.danyazero.obsession.linker.Units.*;

public class InlineStage {

    private final Trail trail;
    private final Closure closure;
    private final Diagnostics diagnostics;

    private InlineStage(Closure closure, Diagnostics diagnostics) {
        this.closure = closure;
        this.trail = new Trail((unit, positon) -> frameOf(closure.units().get(unit), positon));
        this.diagnostics = diagnostics;
    }

    public static Inlined of(String root, Closure closure, Diagnostics diagnostics) {
        var stage = new InlineStage(closure, diagnostics);
        var views = new LinkedHashMap<String, Expression>();

        for (var unit : closure.units().values()) {
            stage.checkRepeats(unit);
            
            if (unit.qualifiedName().equals(root) || !isInlinable(unit)) {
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
        var props = values(reference.props(), args);
        var seeds = values(reference.seeds(), args);
        var kept = new ComponentReference(reference.qualifiedName(), props, seeds, reference.position());

        var target = closure.units().get(reference.qualifiedName());
        if (target == null) return kept;

        checkContent(reference, target);

        if (!isInlinable(target)) return kept;

        if (trail.contains(reference.qualifiedName())) {
            reportCycle(reference);
            return kept;
        }

        trail.enter(reference.qualifiedName(), reference.position());
        try {
            return expand(viewOf(target), byField(props));
        } finally {
            trail.leave();
        }
    }

    private void checkRepeats(Unit unit) {
        var shown = new HashSet<String>();
        var reported = new HashSet<String>();

        for (var slot : Slots.in(viewOf(unit))) {
            if (shown.add(slot.name()) || !reported.add(slot.name())) continue;

            diagnostics.error(
                    ErrorCode.LINK_SLOT_REPEATED,
                    List.of(unit.qualifiedName(), slot.name()),
                    List.of(frameOf(unit, slot.position()))
            );
        }
    }

    private void checkContent(ComponentReference reference, Unit target) {
        var given = reference.props().stream()
                .map(FieldValue::field)
                .collect(Collectors.toSet());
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

    private static Map<String, Expression> byField(List<FieldValue> fields) {
        return fields.stream().collect(Collectors.toMap(FieldValue::field, FieldValue::value));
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

    private List<FieldValue> values(List<FieldValue> fields, Map<String, Expression> args) {
        return fields.stream()
                .map(it -> new FieldValue(it.field(), expand(it.value(), args)))
                .toList();
    }

    private boolean isProp(VariableExpression variable) {
        return variable.kind() == VariableKind.PROP || variable.kind() == VariableKind.REACTIVE_PROP;
    }

}
