package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.CatchClause;
import ua.danyazero.obsession.blueprint.Position;

import java.util.List;

public record TryStatement(
        BlockExpression body,
        List<CatchClause> catches,
        BlockExpression finallyBlock,
        Position position
) implements Expression {

    public TryStatement {
        catches = List.copyOf(catches);
        if (catches.isEmpty() && finallyBlock == null) {
            throw new IllegalArgumentException("A try statement has a catch clause or a finally block");
        }
    }
}
