package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.List;

public record HeadNode(
        List<Expression> children,
        Position position
) implements Expression {

    public HeadNode {
        children = List.copyOf(children);
    }
}
