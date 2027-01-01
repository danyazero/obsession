package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

public record LocalDeclaration(
        VariableExpression variable,
        Expression value,
        Position position
) implements Expression {

    public LocalDeclaration {
        if (variable.kind() != VariableKind.LOCAL) {
            throw new IllegalArgumentException("A handler declares only a local variable, but the variable is " + variable);
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        return value == null ? Set.of() : value.reactiveRefs();
    }
}
