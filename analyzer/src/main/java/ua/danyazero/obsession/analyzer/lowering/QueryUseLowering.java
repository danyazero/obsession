package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.QueryData;
import ua.danyazero.obsession.blueprint.expression.QueryRefetch;

import java.util.Optional;

class QueryUseLowering {

    private final Javac javac;
    private final Diagnostics diagnostics;

    QueryUseLowering(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.diagnostics = diagnostics;
    }

    Expression data(Scope query, Scope scope) {
        return nameOf(query)
                .<Expression>map(it -> new QueryData(it, javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    Expression refetch(Scope query, Scope scope) {
        if (!scope.inHandler()) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_WRITE_OUTSIDE_HANDLER, scope.path().getLeaf());
        }

        return nameOf(query)
                .<Expression>map(it -> new QueryRefetch(it, javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    Optional<String> nameOf(Scope query) {
        var name = javac.variableOf(query)
                .filter(it -> isQuery(query) && PlaceLowering.isName(query.path().getLeaf()) && PlaceLowering.isFieldOfOwner(it, query))
                .map(it -> it.getSimpleName().toString());
        if (name.isEmpty()) {
            diagnostics.error(query.path(), ErrorCode.QUERY_AS_VALUE, query.path().getLeaf());
        }

        return name;
    }

    boolean isQuery(Scope scope) {
        return javac.variableOf(scope)
                .filter(it -> javac.isQuery(it.asType()))
                .isPresent();
    }
}
