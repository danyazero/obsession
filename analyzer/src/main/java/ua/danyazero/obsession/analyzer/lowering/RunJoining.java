package ua.danyazero.obsession.analyzer.lowering;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import ua.danyazero.obsession.blueprint.CatchClause;
import ua.danyazero.obsession.blueprint.ExpressionMapper;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.CallbackCall;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
import ua.danyazero.obsession.blueprint.expression.ListAdd;
import ua.danyazero.obsession.blueprint.expression.ListClear;
import ua.danyazero.obsession.blueprint.expression.ListRemoveIf;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.LocalDeclaration;
import ua.danyazero.obsession.blueprint.expression.RefAction;
import ua.danyazero.obsession.blueprint.expression.RefRead;
import ua.danyazero.obsession.blueprint.expression.ServerRun;
import ua.danyazero.obsession.blueprint.expression.TryStatement;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

final class RunJoining {

    private static final int NONE = -1;

    private int request = NONE;
    private int next;
    private final Set<String> written = new HashSet<>();

    private RunJoining() {
    }

    static Expression join(Expression body) {
        return new RunJoining().statement(body);
    }

    private Expression statement(Expression statement) {
        return switch (statement) {
            case ServerRun run -> run(run);
            case BlockExpression block -> block(block);
            case TryStatement attempt -> new TryStatement(
                    block(attempt.body()),
                    attempt.catches().stream()
                            .map(it -> new CatchClause(it.types(), it.variable(), (BlockExpression) join(it.body()), it.position()))
                            .toList(),
                    attempt.finallyBlock() == null ? null : block(attempt.finallyBlock()),
                    attempt.position()
            );
            case IfStatement condition -> {
                var tested = nested(condition.condition());
                close();
                yield new IfStatement(
                        tested,
                        join(condition.then()),
                        condition.otherwise() == null ? null : join(condition.otherwise()),
                        condition.position()
                );
            }
            case CallbackCall call when call.callback() instanceof HandlerExpression helper -> {
                var arguments = call.arguments().stream()
                        .map(this::nested)
                        .toList();
                close();
                var joined = new CallbackCall(new HandlerExpression(helper.name(), helper.parameters(), join(helper.body()), helper.position()),
                        arguments, call.position());
                close();
                yield joined;
            }
            case AssignmentExpression assignment when isPlain(assignment.expression()) ->
                    written(assignment.over(), nested(assignment));
            case LocalDeclaration local when local.value() == null || isPlain(local.value()) ->
                    written(local.variable(), nested(local));
            case ListAdd add when isPlain(add.value()) -> written(add.list(), nested(add));
            case ListClear clear -> written(clear.list(), nested(clear));
            case ListRemoveIf remove when isPlain(remove.where().predicate()) -> written(remove.list(), nested(remove));
            case RefAction action when (action.value() == null || isPlain(action.value()))
                                       && action.changes().stream().allMatch(it -> isPlain(it.value())) ->
                    written(action.ref(), nested(action));
            default -> {
                var joined = nested(statement);
                close();
                yield joined;
            }
        };
    }

    private Expression nested(Expression expression) {
        return switch (expression) {
            case ServerRun run -> run(run);
            case HandlerExpression handler -> new HandlerExpression(handler.name(), handler.parameters(), join(handler.body()), handler.position());
            case ConditionExpression condition -> {
                var tested = nested(condition.condition());
                close();
                yield new ConditionExpression(tested, join(condition.left()), join(condition.right()), condition.position());
            }
            default -> ExpressionMapper.map(expression, this::nested);
        };
    }

    private BlockExpression block(BlockExpression block) {
        return new BlockExpression(
                block.statements().stream()
                        .map(this::statement)
                        .toList(),
                block.position()
        );
    }

    private Expression run(ServerRun run) {
        var reads = readsOf(run);
        if (request == NONE || reads.isEmpty() || reads.get().stream().anyMatch(written::contains)) {
            close();
            request = run.request();
        }

        return new ServerRun(run.owner(), run.action(), request, next++, run.arguments(), run.writes(), run.value(), run.position());
    }

    private Expression written(Expression target, Expression statement) {
        if (request == NONE) return statement;

        switch (target) {
            case VariableExpression variable -> written.add(variable.name());
            case RefRead read when read.ref() instanceof VariableExpression variable -> written.add(variable.name());
            default -> close();
        }

        return statement;
    }

    private void close() {
        request = NONE;
        next = 0;
        written.clear();
    }

    private static Optional<Set<String>> readsOf(ServerRun run) {
        var names = new HashSet<String>();
        for (var argument : run.arguments()) {
            switch (argument.value()) {
                case VariableExpression variable -> names.add(variable.name());
                case RefRead read when read.ref() instanceof VariableExpression variable -> names.add(variable.name());
                default -> {
                    return Optional.empty();
                }
            }
        }

        return Optional.of(names);
    }

    private static boolean isPlain(Expression value) {
        return value instanceof LiteralExpression || value instanceof VariableExpression || value instanceof ServerRun;
    }
}
