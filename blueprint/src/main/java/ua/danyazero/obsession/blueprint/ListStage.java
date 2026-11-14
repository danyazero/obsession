package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

public sealed interface ListStage {

    ListStage REVERSED = new Reversed();

    record Where(VariableExpression item, Expression predicate) implements ListStage { }

    record SortedBy(String field) implements ListStage { }

    record Reversed() implements ListStage { }
}
