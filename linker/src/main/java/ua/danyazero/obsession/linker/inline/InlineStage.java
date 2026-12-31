package ua.danyazero.obsession.linker.inline;

import ua.danyazero.obsession.blueprint.expression.CallbackReference;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.EachNode;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.LetExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.ListQuery;
import ua.danyazero.obsession.blueprint.expression.ListRemoveIf;
import ua.danyazero.obsession.blueprint.expression.ListSum;
import ua.danyazero.obsession.blueprint.expression.NonNull;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.linker.Children;
import ua.danyazero.obsession.blueprint.ExpressionMapper;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.linker.Units;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.*;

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
            var reads = Units.fieldReadsOf(unit);
            reportFields(unit, reads, diagnostics);

            if (!isBoundary(unit) && reads.isEmpty()) {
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

    public static Expression ofView(Unit owner, Expression view, Closure closure, Diagnostics diagnostics) {
        var units = new LinkedHashMap<>(closure.units());
        units.put(owner.qualifiedName(), owner);
        var stage = new InlineStage(new Closure(units), closure.units().keySet(), diagnostics);

        return stage.expandAt(owner, view);
    }

    private Expression boundary(Unit unit) {
        return expandAt(unit, viewOf(unit));
    }

    private Expression expandAt(Unit unit, Expression view) {
        trail.enter(unit.qualifiedName());
        try {
            return expand(view, null, namesOf(view));
        } finally {
            trail.leave();
        }
    }

    private Expression expand(Expression node, Map<String, Expression> args, Set<String> names) {

        return switch (node) {
            case ComponentReference reference -> place(reference, args, names);
            case VariableExpression variable when args != null && isFromArgument(variable) -> substitute(variable, args);
            case VariableExpression variable when args != null && isVariableOfTheView(variable) -> renamed(variable, args);
            case SlotExpression slot when args != null -> args.getOrDefault(slot.name(), slot);
            case LetExpression let when args != null -> let(let, args, names);
            case EachNode each when args != null -> each(each, args, names);
            case ListQuery query when args != null -> query(query, args, names);
            case ListRemoveIf remove when args != null -> new ListRemoveIf(expand(remove.list(), args, names), where(remove.where(), args, names), remove.position());
            case ListSum sum when args != null -> sum(sum, args, names);
            case HandlerExpression handler when args != null -> handler(handler, args, names);
            case CallbackReference reference when args != null -> referenced(reference, expand(reference.callback(), args, names));
            case NonNull check when args != null -> checked(expand(check.value(), args, names));
            default -> simplified(ExpressionMapper.map(node, child -> expand(child, args, names)));
        };
    }

    private static Expression simplified(Expression node) {
        return switch (node) {
            case BinaryExpression binary -> compared(binary);
            case ElementNode element -> withoutNullHandlers(element);
            default -> node;
        };
    }

    private static Expression compared(BinaryExpression binary) {
        var handlerAndNull = isCallback(binary.left()) && LiteralExpression.isNull(binary.right())
                || LiteralExpression.isNull(binary.left()) && isCallback(binary.right());

        return handlerAndNull
                ? new LiteralExpression(binary.kind() == BinaryOperator.NOT_EQUAL, LiteralKind.BOOLEAN, binary.position())
                : binary;
    }

    private static Expression referenced(CallbackReference reference, Expression callback) {
        return isCallback(callback) ? callback : new CallbackReference(callback, reference.method(), reference.position());
    }

    private static ElementNode withoutNullHandlers(ElementNode element) {
        var events = element.events().stream()
                .filter(it -> !LiteralExpression.isNull(it.handler()))
                .toList();

        return new ElementNode(element.tag(), element.kind(), element.attributes(), events, element.styles(), element.mount(), element.children(), element.position());
    }

    private static Expression checked(Expression value) {
        return value.isNeverNull() ? value : new NonNull(value);
    }

    private Expression let(LetExpression let, Map<String, Expression> args, Set<String> names) {
        var scope = new HashMap<>(args);
        var bindings = new ArrayList<LocalBinding>();
        for (var binding : let.bindings()) {
            var value = expand(binding.value(), scope, names);
            var ref = VariableExpression.localRef(binding.name());
            if (!value.isReactive() && !binding.valueType().isConvertedTo(binding.type())) {
                scope.put(ref, value.parenthesized());
                continue;
            }
            var name = freeName(binding.name(), names);
            scope.put(ref, new VariableExpression(name, VariableKind.DERIVED, binding.position()));
            bindings.add(new LocalBinding(name, binding.type(), binding.valueType(), value, binding.position()));
        }
        var body = expand(let.body(), scope, names);

        return bindings.isEmpty() ? body : new LetExpression(bindings, body, let.position());
    }

    private Expression each(EachNode each, Map<String, Expression> args, Set<String> names) {
        var source = expand(each.source(), args, names);
        var scope = new HashMap<>(args);
        var item = introduce(each.item(), scope, names);

        return new EachNode(source, item, each.itemType(), expand(each.body(), scope, names), each.key(), each.position());
    }

    private Expression query(ListQuery query, Map<String, Expression> args, Set<String> names) {
        var root = expand(query.root(), args, names);
        var stages = new ArrayList<ListStage>();
        for (var stage : query.stages()) {
            stages.add(stage instanceof ListStage.Where where ? where(where, args, names) : stage);
        }

        return new ListQuery(root, stages, query.position());
    }

    private ListStage.Where where(ListStage.Where where, Map<String, Expression> args, Set<String> names) {
        var scope = new HashMap<>(args);
        var item = introduce(where.item(), scope, names);

        return new ListStage.Where(item, expand(where.predicate(), scope, names));
    }

    private Expression sum(ListSum sum, Map<String, Expression> args, Set<String> names) {
        var list = expand(sum.list(), args, names);
        var scope = new HashMap<>(args);
        var item = introduce(sum.item(), scope, names);

        return new ListSum(list, item, expand(sum.value(), scope, names), sum.type(), sum.position());
    }

    private Expression handler(HandlerExpression handler, Map<String, Expression> args, Set<String> names) {
        var scope = new HashMap<>(args);
        var parameters = handler.parameters().stream()
                .map(it -> introduce(it, scope, names))
                .toList();

        return new HandlerExpression(handler.name(), handler.type(), parameters, expand(handler.body(), scope, names), handler.position());
    }

    private static VariableExpression introduce(VariableExpression variable, Map<String, Expression> scope, Set<String> names) {
        var renamed = new VariableExpression(freeName(variable.name(), names), variable.kind(), variable.position());
        scope.put(variable.ref(), renamed);

        return renamed;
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

    private static Expression renamed(VariableExpression read, Map<String, Expression> args) {
        var value = args.get(read.ref());
        if (value == null) return read;

        return value instanceof VariableExpression renamed && renamed.kind() == read.kind()
                ? new VariableExpression(renamed.name(), renamed.kind(), read.position())
                : value;
    }

    private Expression place(ComponentReference reference, Map<String, Expression> args, Set<String> names) {
        var arguments = reference.arguments().stream()
                .map(it -> new Argument(it.type(), it.valueType(), expand(it.value(), args, names), it.targets()))
                .toList();
        var kept = new ComponentReference(reference.qualifiedName(), arguments, reference.position());

        var target = closure.units().get(reference.qualifiedName());
        if (target == null) return kept;

        var values = valuesOf(kept);
        checkContent(reference, values.keySet(), target);

        var unset = Props.unset(propsOf(target), List.of(viewOf(target)), values.keySet());
        if (!unset.isEmpty() && !callsConstructorOf(target, reference)) {
            reportMissing(reference, unset);
            return kept;
        }
        if (!inlinable.contains(target.qualifiedName())) return kept;

        if (trail.contains(reference.qualifiedName())) {
            throw new IllegalStateException("The inline stage needs a closure without cycles, but " + reference.qualifiedName() + " contains itself");
        }

        var locals = declareProps(kept, target, values, names);
        trail.enter(reference.qualifiedName(), reference.position());
        try {
            var view = expand(viewOf(target), values, names);

            return locals.isEmpty() ? view : new LetExpression(locals, view, reference.position());
        } finally {
            trail.leave();
        }
    }

    private static List<LocalBinding> declareProps(ComponentReference reference, Unit target, Map<String, Expression> values, Set<String> names) {
        var valueTypes = valueTypesOf(reference);
        var read = Props.readIn(viewOf(target));
        var locals = new ArrayList<LocalBinding>();
        for (var prop : propsOf(target)) {
            if (!read.contains(prop.name())) continue;

            var isUnset = values.putIfAbsent(prop.name(), prop.value()) == null;
            var valueType = valueTypes.getOrDefault(prop.name(), prop.type());
            if (prop.isCallback() || !isUnset && !valueType.isConvertedTo(prop.type())) continue;

            var name = freeName(prop.name(), names);
            locals.add(new LocalBinding(name, prop.type(), valueType, values.get(prop.name()), reference.position()));
            values.put(prop.name(), new VariableExpression(name, VariableKind.DERIVED, reference.position()));
        }

        return locals;
    }

    private static boolean callsConstructorOf(Unit target, ComponentReference reference) {
        var given = reference.arguments().stream()
                .map(Argument::targets)
                .toList();

        return constructorsOf(target).stream()
                .map(it ->
                        it.parameters().stream()
                        .map(ParameterBinding::targets)
                        .toList())
                .anyMatch(given::equals);
    }

    private static Map<String, TypeRef> valueTypesOf(ComponentReference reference) {
        var types = new HashMap<String, TypeRef>();
        for (var argument : reference.arguments()) {
            for (var target : argument.targets()) {
                if (target instanceof Target.Prop(String field)) types.put(field, argument.valueType());
            }
        }

        return types;
    }

    private static Map<String, Expression> valuesOf(ComponentReference reference) {
        var values = new HashMap<String, Expression>();
        for (var argument : reference.arguments()) {
            for (var target : argument.targets()) {
                switch (target) {
                    case Target.Prop(String field) -> values.put(field, argument.value());
                    case Target.Bound(String field) -> values.put(field, argument.value());
                    case Target.StateSeed ignored -> { }
                }
            }
        }

        return values;
    }

    private static Set<String> namesOf(Expression view) {
        var names = new HashSet<String>();
        var pending = new ArrayDeque<Expression>();
        pending.push(view);
        while (!pending.isEmpty()) {
            var node = pending.pop();
            switch (node) {
                case LetExpression let -> let.bindings().forEach(it -> names.add(it.name()));
                case VariableExpression variable when isVariableOfTheView(variable) -> names.add(variable.name());
                default -> { }
            }
            Children.of(node).forEach(pending::push);
        }

        return names;
    }

    private static String freeName(String name, Set<String> names) {
        if (names.add(name)) return name;

        var synthetic = name.lastIndexOf('$');
        var stem = synthetic < 0 ? name : name.substring(0, synthetic + 1);
        for (var n = synthetic < 0 ? 1 : 0; ; n++) {
            if (names.add(stem + n)) return stem + n;
        }
    }

    private static boolean isCallback(Expression value) {
        return value instanceof HandlerExpression || value instanceof CallbackReference;
    }

    private static boolean isVariableOfTheView(VariableExpression variable) {
        return switch (variable.kind()) {
            case DERIVED, LOOP_ITEM, LOCAL, EVENT -> true;
            case STATE, PROP, REACTIVE_PROP, BOUND, FIELD -> false;
        };
    }

    private boolean isFromArgument(VariableExpression variable) {
        return switch (variable.kind()) {
            case PROP, REACTIVE_PROP, BOUND -> true;
            case STATE, DERIVED, LOOP_ITEM, LOCAL, EVENT, FIELD -> false;
        };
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

    private void reportMissing(ComponentReference reference, List<PropField> unset) {
        for (var prop : unset) {
            diagnostics.error(
                    ErrorCode.LINK_INLINE_PROP_MISSING,
                    List.of(reference.qualifiedName(), prop.name()),
                    trail.framesAt(reference.position())
            );
        }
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
}
