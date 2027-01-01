package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.StatusExpression;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class HandlerStatuses {

    private HandlerStatuses() { }

    static Set<String> of(List<Expression> expressions) {
        var names = new LinkedHashSet<String>();
        for (var expression : expressions) {
            switch (expression) {
                case StatusExpression status when status.owner().kind() == StatusOwner.Kind.HANDLER -> names.add(status.owner().name());
                case HandlerExpression handler when handler.name() != null && ServerRuns.has(handler) -> names.add(handler.name());
                default -> { }
            }
        }

        return names;
    }
}
