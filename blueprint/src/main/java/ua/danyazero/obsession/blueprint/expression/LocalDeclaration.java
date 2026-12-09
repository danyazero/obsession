package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

public record LocalDeclaration(
        VariableExpression variable,
        String type,
        Expression value,
        Position position
) implements Expression {

    public LocalDeclaration {
        if (variable.kind() != VariableKind.LOCAL) {
            throw new IllegalArgumentException("A handler declares only a local variable, but the variable is " + variable);
        }
    }
}
