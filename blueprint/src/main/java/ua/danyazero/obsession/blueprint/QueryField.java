package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public record QueryField(
        String name,
        TypeRef type,
        String action,
        List<String> dependencies,
        List<RunArgument> arguments,
        int debounceMillis,
        Expression enabled
) {

    public QueryField {
        dependencies = List.copyOf(dependencies);
        arguments = List.copyOf(arguments);
        if (debounceMillis < 0) {
            throw new IllegalArgumentException("The query " + name + " has the debounce " + debounceMillis + " ms, which is negative");
        }
        var keys = new HashSet<String>();
        for (var argument : arguments) {
            if (!keys.add(argument.key())) {
                throw new IllegalArgumentException("The query " + name + " has the argument " + argument.key() + " two times");
            }
        }
    }

    public List<Expression> expressions() {
        var expressions = new ArrayList<Expression>();
        arguments.forEach(it -> expressions.add(it.value()));
        if (enabled != null) expressions.add(enabled);

        return expressions;
    }
}
