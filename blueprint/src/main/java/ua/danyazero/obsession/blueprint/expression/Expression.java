package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public sealed interface Expression
        permits AssignmentExpression, Attribute, BinaryExpression,
        BlockExpression, ComponentReference, ConditionExpression,
        EachNode, ElementNode, EnumConstantExpression, ErrorExpression,
        EventAttribute, HandlerExpression, JavaDouble, ListAdd, ListQuery,
        ListReload, ListSize, LiteralExpression, MemberExpression,
        ParenthesisExpression, RecordPatch, RecordValue, RefAction, RefRead,
        SlotExpression, StyleVariable, TextNode, TruncatingDivide, UnaryExpression,
        VariableExpression {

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
