package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public sealed interface Expression
        permits AssignmentExpression, Attribute, BinaryExpression, BlockExpression, CallbackCall, ComponentReference, ConditionExpression, EachNode, ElementNode, EnumConstantExpression, ErrorExpression, EventAttribute, HandlerExpression, HeadNode, IfStatement, ItemPlace, JavaDouble, LetExpression, StandardCall, ListAdd, ListQuery, ListSize, ListValue, LiteralExpression, LocalDeclaration, MemberExpression, NonNull, ParenthesisExpression, RecordPatch, RecordValue, RefAction, RefRead, ReturnStatement, ServerRun, SlotExpression, StatusExpression, StyleVariable, TextNode, TruncatingDivide, TryStatement, UnaryExpression, VariableExpression {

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
            case NonNull check -> new NonNull(check.value().parenthesized());
            default -> this;
        };
    }

}
