package ua.danyazero.obsession.blueprint.expression;

public sealed interface QueryExpression extends Expression permits QueryData, QueryRefetch {

    String query();
}
