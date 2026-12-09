package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.List;

public record CatchClause(
        List<String> types,
        VariableExpression variable,
        BlockExpression body,
        Position position
) {

    public CatchClause {
        types = List.copyOf(types);
        if (types.isEmpty()) {
            throw new IllegalArgumentException("A catch clause catches at least one type");
        }
        if (variable.kind() != VariableKind.LOCAL) {
            throw new IllegalArgumentException("The parameter of a catch clause is a local variable, but it is " + variable);
        }
    }
}
