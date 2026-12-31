package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record WidgetRead(
        String widget,
        Position position
) implements Expression {
}
