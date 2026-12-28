package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Props {

    private Props() { }

    public static List<PropField> unset(List<PropField> props, List<Expression> readers, Set<String> given) {
        var read = new HashSet<String>();
        readers.forEach(it -> collect(it, read));

        return props.stream()
                .filter(it -> read.contains(it.name()) && !given.contains(it.name()))
                .toList();
    }

    public static Set<String> readIn(Expression view) {
        var names = new HashSet<String>();
        collect(view, names);

        return names;
    }

    private static void collect(Expression node, Set<String> names) {
        if (node instanceof VariableExpression variable && isProp(variable.kind())) names.add(variable.name());

        ExpressionMapper.map(node, child -> {
            collect(child, names);
            return child;
        });
    }

    private static boolean isProp(VariableKind kind) {
        return switch (kind) {
            case PROP, REACTIVE_PROP -> true;
            case STATE, BOUND, FIELD, DERIVED, LOOP_ITEM, LOCAL, EVENT -> false;
        };
    }
}
