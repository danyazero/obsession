package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;

import java.util.List;

public record Argument(
      String type,
      Expression value,
      List<Target> targets
) {

    public Argument {
        targets = List.copyOf(targets);
    }
}
