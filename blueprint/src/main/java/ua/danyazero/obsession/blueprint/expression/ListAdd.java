package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.ListEnd;
import ua.danyazero.obsession.blueprint.Position;

public record ListAdd(
        Expression list,
        Expression value,
        ListEnd end,
        Position position
) implements ListChange { }
