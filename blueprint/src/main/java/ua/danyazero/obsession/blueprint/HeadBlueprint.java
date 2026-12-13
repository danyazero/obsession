package ua.danyazero.obsession.blueprint;

import java.util.List;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record HeadBlueprint(
    String qualifiedName,
    String simpleName,
    String sourceFile,
    List<PropField> props,
    List<ConstructorBinding> constructors,
    Expression view
) { }
