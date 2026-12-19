package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.generator.names.JsNames;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class JsServerHandler {

    private final JsExpressions expressions;
    private final JsStatements statements;
    private final ServerCalls calls;
    private final String status;

    JsServerHandler(JsExpressions expressions, ServerCalls calls, String status) {
        this.expressions = expressions;
        this.statements = expressions.statements();
        this.calls = calls;
        this.status = status;
    }

    static String status(HandlerExpression handler) {
        return handler.name() == null ? "null" : JsNames.status(handler.name());
    }

    void print(JsWriter js, String before, HandlerExpression handler, String after) {
        js.open(before + "async " + JsExpressions.parameters(handler) + " => {");
        var names = new LinkedHashSet<String>();
        locals(handler.body(), names);
        for (var request : calls.requests()) {
            names.add(ServerCalls.name(request));
        }
        js.line("let " + String.join(", ", names) + ";");
        block(js, handler.body());
        js.close("}" + after);
    }

    private void locals(Expression body, Set<String> names) {
        switch (body) {
            case BlockExpression block -> block.statements().forEach(it -> locals(it, names));
            case LocalDeclaration local -> names.add(expressions.value(local.variable()));
            case ServerRun run -> run.writes().stream()
                    .filter(it -> it.target().kind() == VariableKind.LOCAL)
                    .forEach(it -> names.add(expressions.value(it.target())));
            case IfStatement condition -> {
                locals(condition.then(), names);
                if (condition.otherwise() != null) locals(condition.otherwise(), names);
            }
            case TryStatement attempt -> {
                locals(attempt.body(), names);
                attempt.catches().forEach(it -> locals(it.body(), names));
                if (attempt.finallyBlock() != null) locals(attempt.finallyBlock(), names);
            }
            default -> { }
        }
    }

    private void block(JsWriter js, Expression body) {
        var batch = new ArrayList<Consumer<JsWriter>>();
        for (var statement : JsStatements.statements(body)) {
            if (statement instanceof LocalDeclaration local && local.value() == null) {
                continue;
            }
            if (!ServerRuns.has(statement)) {
                batch.add(it -> statements.line(it, statement, true));
                continue;
            }
            switch (statement) {
                case ServerRun run -> await(js, run, false, batch);
                case CallbackCall call when ServerRuns.isAsynchronous(call) -> {
                    for (var argument : call.arguments()) {
                        awaitAll(js, argument, batch);
                    }
                    helper(js, call, false, batch);
                }
                case IfStatement condition -> {
                    awaitAll(js, condition.condition(), batch);
                    batch(js, batch);
                    statements.ifStatement(js, condition, this::block);
                }
                case TryStatement attempt -> {
                    batch(js, batch);
                    statements.tryStatement(js, attempt, this::block);
                }
                default -> {
                    awaitAll(js, statement, batch);
                    batch.add(it -> statements.line(it, statement, true));
                }
            }
        }
        batch(js, batch);
    }

    private void awaitAll(JsWriter js, Expression expression, List<Consumer<JsWriter>> batch) {
        for (var part : ServerRuns.awaited(expression)) {
            switch (part) {
                case ServerRun run -> await(js, run, true, batch);
                case CallbackCall call -> helper(js, call, true, batch);
                default -> throw new IllegalStateException("A server run or a helper method is awaited, but the part is " + part);
            }
        }
    }

    private void helper(JsWriter js, CallbackCall call, boolean keep, List<Consumer<JsWriter>> batch) {
        batch(js, batch);
        var helper = (HandlerExpression) call.callback();
        var result = keep ? "const " + ServerCalls.result(call) + " = " : "";
        js.open(result + "await (async " + JsExpressions.parameters(helper) + " => {");
        var names = new LinkedHashSet<String>();
        locals(helper.body(), names);
        if (!names.isEmpty()) {
            js.line("let " + String.join(", ", names) + ";");
        }
        block(js, helper.body());
        var arguments = call.arguments().stream()
                .map(expressions::value)
                .collect(Collectors.joining(", ", "(", ")"));
        js.dedent().line("})" + arguments + ";");
    }

    private void await(JsWriter js, ServerRun run, boolean keep, List<Consumer<JsWriter>> batch) {
        batch(js, batch);
        if (run.index() == 0) {
            call(js, run.request());
        }

        var invocation = "await " + expressions.runtime(RuntimeName.RUN) + "(" + ServerCalls.name(run.request()) + ", " + run.index() + ")";
        if (run.writes().isEmpty() && !keep) {
            js.line(invocation + ";");
            return;
        }

        var result = ServerCalls.result(run);
        js.line("const " + result + " = " + invocation + ";");
        for (var write : run.writes()) {
            var value = result + ".set." + write.key();
            if (write.target().kind() == VariableKind.STATE) {
                batch.add(it -> it.line(JsNames.state(write.target().name()) + "(" + value + ");"));
            } else {
                js.line(expressions.value(write.target()) + " = " + value + ";");
            }
        }
    }

    private void call(JsWriter js, int request) {
        var runs = calls.request(request);
        js.open(ServerCalls.name(request) + " = await " + expressions.runtime(RuntimeName.CALL) + "(" + status + ", " + JsWriter.string(calls.hash(request)) + ", [");
        for (int i = 0; i < runs.size(); i++) {
            js.line(run(runs.get(i)) + (i < runs.size() - 1 ? "," : ""));
        }
        js.close("]);");
    }

    private String run(ServerRun run) {
        var text = new StringBuilder("{ action: " + JsWriter.string(run.action()) + ", args: () => (");
        if (run.arguments().isEmpty()) {
            text.append("{}");
        } else {
            text.append(run.arguments().stream()
                    .map(it -> it.key() + ": " + expressions.value(it.value()))
                    .collect(Collectors.joining(", ", "{ ", " }")));
        }
        text.append(")");
        if (!run.writes().isEmpty()) {
            text.append(run.writes().stream()
                    .map(it -> JsWriter.string(it.key()))
                    .collect(Collectors.joining(", ", ", writes: [", "]")));
        }

        return text.append(" }").toString();
    }

    private void batch(JsWriter js, List<Consumer<JsWriter>> batch) {
        if (batch.isEmpty()) return;

        js.line(expressions.runtime(RuntimeName.START_BATCH) + "();");
        js.open("try {");
        for (var statement : batch) {
            statement.accept(js);
        }
        js.next("} finally {");
        js.line(expressions.runtime(RuntimeName.END_BATCH) + "();");
        js.close("}");
        batch.clear();
    }
}
