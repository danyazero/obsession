package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.plan.*;

import java.util.ArrayList;
import java.util.List;

final class ServerRuns {

    private ServerRuns() { }

    static List<ServerRun> in(Expression expression) {
        var parts = new ArrayList<Expression>();
        collect(expression, parts, true);

        return parts.stream().map(ServerRun.class::cast).toList();
    }

    static List<Expression> awaited(Expression expression) {
        var parts = new ArrayList<Expression>();
        collect(expression, parts, false);

        return parts;
    }

    static boolean has(Expression expression) {
        return !in(expression).isEmpty();
    }

    static boolean has(UnitPlan unit) {
        return unit.roots().stream().anyMatch(ServerRuns::has);
    }

    static boolean isAsynchronous(CallbackCall call) {
        return call.callback() instanceof HandlerExpression helper && has(helper);
    }

    private static void collect(Expression expression, List<Expression> parts, boolean helpers) {
        if (expression == null) return;

        switch (expression) {
            case ServerRun run -> parts.add(run);
            case BlockExpression block -> block.statements().forEach(it -> collect(it, parts, helpers));
            case IfStatement condition -> {
                collect(condition.condition(), parts, helpers);
                collect(condition.then(), parts, helpers);
                collect(condition.otherwise(), parts, helpers);
            }
            case TryStatement attempt -> {
                collect(attempt.body(), parts, helpers);
                attempt.catches().forEach(it -> collect(it.body(), parts, helpers));
                collect(attempt.finallyBlock(), parts, helpers);
            }
            case LocalDeclaration local -> collect(local.value(), parts, helpers);
            case ReturnStatement returned -> collect(returned.value(), parts, helpers);
            case AssignmentExpression assignment -> {
                collect(assignment.over(), parts, helpers);
                collect(assignment.expression(), parts, helpers);
            }
            case CallbackCall call when !helpers && isAsynchronous(call) -> {
                call.arguments().forEach(it -> collect(it, parts, false));
                parts.add(call);
            }
            case CallbackCall call -> {
                collect(call.callback(), parts, helpers);
                call.arguments().forEach(it -> collect(it, parts, helpers));
            }
            case FunctionCall call -> call.arguments().forEach(it -> collect(it, parts, helpers));
            case ComponentMethodCall call -> call.arguments().forEach(it -> collect(it, parts, helpers));
            case CallbackReference reference -> collect(reference.callback(), parts, helpers);
            case HandlerExpression handler -> collect(handler.body(), parts, helpers);
            case ListAdd add -> {
                collect(add.list(), parts, helpers);
                collect(add.value(), parts, helpers);
            }
            case ListClear clear -> collect(clear.list(), parts, helpers);
            case ListRemoveIf remove -> {
                collect(remove.list(), parts, helpers);
                collect(remove.where().predicate(), parts, helpers);
            }
            case ListSum sum -> {
                collect(sum.list(), parts, helpers);
                collect(sum.value(), parts, helpers);
            }
            case RefAction action -> {
                collect(action.ref(), parts, helpers);
                fields(action.changes(), parts, helpers);
                collect(action.value(), parts, helpers);
            }
            case RecordValue record -> fields(record.fields(), parts, helpers);
            case RecordPatch patch -> {
                collect(patch.base(), parts, helpers);
                fields(patch.changes(), parts, helpers);
            }
            case ListValue list -> list.items().forEach(it -> collect(it, parts, helpers));
            case ListQuery query -> {
                collect(query.root(), parts, helpers);
                for (var stage : query.stages()) {
                    if (stage instanceof ListStage.Where where) collect(where.predicate(), parts, helpers);
                }
            }
            case ListSize size -> collect(size.list(), parts, helpers);
            case ListSnapshot snapshot -> collect(snapshot.list(), parts, helpers);
            case RefRead read -> collect(read.ref(), parts, helpers);
            case ItemPlace place -> collect(place.ref(), parts, helpers);
            case StandardCall call -> call.arguments().forEach(it -> collect(it, parts, helpers));
            case JsCall call -> call.arguments().forEach(it -> collect(it, parts, helpers));
            case WidgetCall call -> {
                collect(call.widget(), parts, helpers);
                call.arguments().forEach(it -> collect(it, parts, helpers));
            }
            case BinaryExpression binary -> {
                collect(binary.left(), parts, helpers);
                collect(binary.right(), parts, helpers);
            }
            case UnaryExpression unary -> collect(unary.operand(), parts, helpers);
            case ConditionExpression condition -> {
                collect(condition.condition(), parts, helpers);
                collect(condition.left(), parts, helpers);
                collect(condition.right(), parts, helpers);
            }
            case ParenthesisExpression parenthesis -> collect(parenthesis.expression(), parts, helpers);
            case MemberExpression member -> collect(member.of(), parts, helpers);
            case TruncatingDivide divide -> {
                collect(divide.left(), parts, helpers);
                collect(divide.right(), parts, helpers);
            }
            case IntegralRemainder remainder -> {
                collect(remainder.left(), parts, helpers);
                collect(remainder.right(), parts, helpers);
            }
            case JavaDouble number -> collect(number.value(), parts, helpers);
            case JavaFloat number -> collect(number.value(), parts, helpers);
            case NonNull check -> collect(check.value(), parts, helpers);
            case NumericCast cast -> collect(cast.value(), parts, helpers);
            case ArithmeticResult result -> collect(result.value(), parts, helpers);
            case LiteralExpression ignored -> { }
            case VariableExpression ignored -> { }
            case EnumConstantExpression ignored -> { }
            case SharedConstant ignored -> { }
            case StatusExpression ignored -> { }
            case QueryExpression ignored -> { }
            case WidgetRead ignored -> { }
            case ElementNode ignored -> { }
            case TextNode ignored -> { }
            case HeadNode ignored -> { }
            case Attribute ignored -> { }
            case StyleVariable ignored -> { }
            case EventAttribute ignored -> { }
            case WidgetMount ignored -> { }
            case EachNode ignored -> { }
            case LetExpression ignored -> { }
            case ComponentReference ignored -> { }
            case SlotExpression ignored -> { }
            case ErrorExpression ignored -> { }
        }
    }

    private static boolean has(PlanNode node) {
        return switch (node) {
            case BoundElement element -> element.events().stream().anyMatch(it -> has(it.handler()))
                                         || element.children().stream().anyMatch(ServerRuns::has);
            case PlainElement element -> element.children().stream().anyMatch(ServerRuns::has);
            case ComponentPlan child -> hasIn(child.arguments());
            case RowComponent row -> hasIn(row.arguments());
            case ShowPlan show -> has(show.whenTrue()) || has(show.whenFalse());
            case ListPlan list -> has(list.row());
            case BoundaryText ignored -> false;
            case SlotPlan ignored -> false;
            case StaticText ignored -> false;
        };
    }

    private static boolean hasIn(List<ArgumentPlan> arguments) {
        for (var argument : arguments) {
            var found = switch (argument) {
                case ValueArgument value -> has(value.value());
                case ViewArgument view -> view.contents().stream()
                        .anyMatch(it -> it instanceof FragmentContent fragment && has(fragment.unit()));
            };
            if (found) return true;
        }

        return false;
    }

    private static void fields(List<FieldValue> fields, List<Expression> parts, boolean helpers) {
        fields.forEach(it -> collect(it.value(), parts, helpers));
    }
}
