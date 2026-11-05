package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record SlotExpression(String name, Position position) implements Expression { }
