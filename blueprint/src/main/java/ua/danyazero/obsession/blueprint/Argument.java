package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

public record Argument(
      TypeRef type,
      TypeRef valueType,
      Expression value,
      List<Target> targets
) {

    public Argument {
        targets = List.copyOf(targets);
    }
}
