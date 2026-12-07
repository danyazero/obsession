package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.Position;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record LetExpression(
        List<LocalBinding> bindings,
        Expression body,
        Position position
) implements Expression {

    public LetExpression {
        bindings = List.copyOf(bindings);
        if (bindings.isEmpty()) {
            throw new IllegalArgumentException("A let expression declares at least one local variable");
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        var refs = new HashSet<>(body.reactiveRefs());
        for (var binding : bindings.reversed()) {
            if (refs.remove(VariableExpression.localRef(binding.name()))) {
                refs.addAll(binding.value().reactiveRefs());
            }
        }

        return Set.copyOf(refs);
    }
}
