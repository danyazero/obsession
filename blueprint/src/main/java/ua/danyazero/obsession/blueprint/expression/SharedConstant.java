package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record SharedConstant(
        String owner,
        String field,
        Position position
) implements Expression {

    public String key() {
        return owner + "#" + field;
    }
}
