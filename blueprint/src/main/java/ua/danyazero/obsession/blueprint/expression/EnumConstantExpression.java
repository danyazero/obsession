package ua.danyazero.obsession.blueprint.expression;

public record EnumConstantExpression(
        String qualifiedName,
        String constant
) implements Expression {
}
