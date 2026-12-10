package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record ReturnStatement(
        Expression value,
        Position position
) implements Expression {

    public ReturnStatement(Position position) {
        this(null, position);
    }

}
