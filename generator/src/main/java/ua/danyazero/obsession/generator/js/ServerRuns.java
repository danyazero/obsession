package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.ArrayList;
import java.util.List;

final class ServerRuns {

    private ServerRuns() { }

    static List<ServerRun> in(Expression expression) {
        var runs = new ArrayList<ServerRun>();
        collect(expression, runs);

        return runs;
    }

    static boolean has(Expression expression) {
        return !in(expression).isEmpty();
    }

    private static void collect(Expression expression, List<ServerRun> runs) {
        if (expression == null) return;

        switch (expression) {
            case ServerRun run -> runs.add(run);
            case BlockExpression block -> block.statements().forEach(it -> collect(it, runs));
            case IfStatement condition -> {
                collect(condition.condition(), runs);
                collect(condition.then(), runs);
                collect(condition.otherwise(), runs);
            }
            case TryStatement attempt -> {
                collect(attempt.body(), runs);
                attempt.catches().forEach(it -> collect(it.body(), runs));
                collect(attempt.finallyBlock(), runs);
            }
            case LocalDeclaration local -> collect(local.value(), runs);
            case ReturnStatement returned -> collect(returned.value(), runs);
            case AssignmentExpression assignment -> {
                collect(assignment.over(), runs);
                collect(assignment.expression(), runs);
            }
            case CallbackCall call -> {
                collect(call.callback(), runs);
                call.arguments().forEach(it -> collect(it, runs));
            }
            case HandlerExpression handler -> collect(handler.body(), runs);
            case ListAdd add -> {
                collect(add.list(), runs);
                collect(add.value(), runs);
            }
            case RefAction action -> {
                collect(action.ref(), runs);
                fields(action.changes(), runs);
                collect(action.value(), runs);
            }
            case RecordValue record -> fields(record.fields(), runs);
            case RecordPatch patch -> {
                collect(patch.base(), runs);
                fields(patch.changes(), runs);
            }
            case ListValue list -> list.items().forEach(it -> collect(it, runs));
            case ListQuery query -> {
                collect(query.root(), runs);
                for (var stage : query.stages()) {
                    if (stage instanceof ListStage.Where where) collect(where.predicate(), runs);
                }
            }
            case ListSize size -> collect(size.list(), runs);
            case RefRead read -> collect(read.ref(), runs);
            case BinaryExpression binary -> {
                collect(binary.left(), runs);
                collect(binary.right(), runs);
            }
            case UnaryExpression unary -> collect(unary.operand(), runs);
            case ConditionExpression condition -> {
                collect(condition.condition(), runs);
                collect(condition.left(), runs);
                collect(condition.right(), runs);
            }
            case ParenthesisExpression parenthesis -> collect(parenthesis.expression(), runs);
            case MemberExpression member -> collect(member.of(), runs);
            case TruncatingDivide divide -> {
                collect(divide.left(), runs);
                collect(divide.right(), runs);
            }
            case JavaDouble number -> collect(number.value(), runs);
            case LiteralExpression ignored -> { }
            case VariableExpression ignored -> { }
            case EnumConstantExpression ignored -> { }
            case ElementNode ignored -> { }
            case TextNode ignored -> { }
            case HeadNode ignored -> { }
            case Attribute ignored -> { }
            case StyleVariable ignored -> { }
            case EventAttribute ignored -> { }
            case EachNode ignored -> { }
            case LetExpression ignored -> { }
            case ComponentReference ignored -> { }
            case SlotExpression ignored -> { }
            case ErrorExpression ignored -> { }
        }
    }

    private static void fields(List<FieldValue> fields, List<ServerRun> runs) {
        fields.forEach(it -> collect(it.value(), runs));
    }
}
