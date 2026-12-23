package ua.danyazero.obsession.blueprint.expression;

public sealed interface ListChange extends Expression permits ListAdd, ListClear, ListRemoveIf {

    Expression list();
}
