package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.Position;

public record ListRemoveIf(
        Expression list,
        ListStage.Where where,
        Position position
) implements ListChange { }
