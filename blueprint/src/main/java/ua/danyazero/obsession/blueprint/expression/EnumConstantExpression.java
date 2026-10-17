package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record EnumConstantExpression(
        String qualifiedName,
        String constant,
        Position position
) implements Expression {
}
