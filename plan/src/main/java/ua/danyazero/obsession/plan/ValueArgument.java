package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.expression.Expression;

import java.util.List;

public record ValueArgument(
        Expression value,
        List<Target> targets
) implements ArgumentPlan {

    public ValueArgument {
        targets = List.copyOf(targets);
    }

    public static ValueArgument of(Argument argument) {
        return new ValueArgument(argument.value(), argument.targets());
    }
}
