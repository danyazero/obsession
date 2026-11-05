package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public sealed interface Expression
        permits ErrorExpression, BinaryExpression, TruncatingDivide,
                JavaDouble, LiteralExpression, VariableExpression,
                AssignmentExpression, ConditionExpression,
                ParenthesisExpression, UnaryExpression, MemberExpression,
                EnumConstantExpression, Attribute, EventAttribute,
                StyleVariable, ElementNode, TextNode, HandlerExpression,
                BlockExpression, ComponentReference, SlotExpression {

    ErrorExpression ERROR = new ErrorExpression();

    Position position();

    default boolean isError() {
        return this instanceof ErrorExpression;
    }

    default Set<String> reactiveRefs() {
        return Set.of();
    }

    default boolean isReactive() {
        return !reactiveRefs().isEmpty();
    }

    default Expression parenthesized() {
        return switch (this) {
            case BinaryExpression ignored -> new ParenthesisExpression(this);
            case ConditionExpression ignored -> new ParenthesisExpression(this);
            case AssignmentExpression ignored -> new ParenthesisExpression(this);
            default -> this;
        };
    }

}
