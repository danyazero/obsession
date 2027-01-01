package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

public sealed interface Expression
        permits ArithmeticResult, AssignmentExpression, Attribute, BinaryExpression, BlockExpression, CallbackCall, CallbackReference, ComponentMethodCall, ComponentReference, ConditionExpression, EachNode, ElementNode, EnumConstantExpression, ErrorExpression, EventAttribute, FunctionCall, HandlerExpression, HeadNode, IfStatement, IntegralRemainder, ItemPlace, JavaDouble, JavaFloat, JsCall, LetExpression, StandardCall, ListChange, ListQuery, ListSize, ListSnapshot, ListSum, ListValue, LiteralExpression, LocalDeclaration, MemberExpression, NonNull, NumericCast, ParenthesisExpression, QueryExpression, RecordPatch, RecordValue, RefAction, RefRead, ReturnStatement, ServerRun, SharedConstant, SlotExpression, StatusExpression, StyleVariable, TextNode, TruncatingDivide, TryStatement, UnaryExpression, VariableExpression, WidgetCall, WidgetMount, WidgetRead {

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
            case ArithmeticResult ignored -> new ParenthesisExpression(this);
            case NonNull check -> new NonNull(check.value().parenthesized());
            default -> this;
        };
    }

    default Expression unchecked() {
        return this instanceof NonNull check ? check.value() : this;
    }

    default boolean isNeverNull() {
        return switch (this) {
            case LiteralExpression literal -> literal.kind() != LiteralKind.NULL;
            case VariableExpression variable -> variable.kind() == VariableKind.EVENT;
            case ParenthesisExpression parenthesis -> parenthesis.expression().isNeverNull();
            case ConditionExpression condition -> condition.left().isNeverNull() && condition.right().isNeverNull();
            case BinaryExpression ignored -> true;
            case UnaryExpression ignored -> true;
            case TruncatingDivide ignored -> true;
            case IntegralRemainder ignored -> true;
            case JavaDouble ignored -> true;
            case JavaFloat ignored -> true;
            case NumericCast ignored -> true;
            case ArithmeticResult ignored -> true;
            case StandardCall ignored -> true;
            case EnumConstantExpression ignored -> true;
            case RecordValue ignored -> true;
            case ListValue ignored -> true;
            case ListQuery ignored -> true;
            case ListSize ignored -> true;
            case ListSnapshot ignored -> true;
            case ListSum ignored -> true;
            case RefRead ignored -> true;
            case ItemPlace place -> place.read().isNeverNull();
            case NonNull ignored -> true;
            default -> false;
        };
    }
}
