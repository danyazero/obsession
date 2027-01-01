package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.CatchClause;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

final class JsStatements {

    private final JsExpressions expressions;

    JsStatements(JsExpressions expressions) {
        this.expressions = expressions;
    }

    void handler(JsWriter js, String before, HandlerExpression handler, String after) {
        js.write(before);
        function(js, handler);
        js.line(after);
    }

    void function(JsWriter js, HandlerExpression handler) {
        var head = JsExpressions.parameters(handler) + " => {";
        var statements = statements(handler.body());
        if (statements.isEmpty()) {
            js.write(head + "}");
            return;
        }

        js.open(head);
        js.line(expressions.runtime(RuntimeName.START_BATCH) + "();");
        js.open("try {");
        for (var statement : statements) {
            line(js, statement, false);
        }
        js.next("} finally {");
        js.line(expressions.runtime(RuntimeName.END_BATCH) + "();");
        js.close("}");
        js.dedent().write("}");
    }

    void helper(JsWriter js, HandlerExpression helper) {
        js.write("(");
        plain(js, JsExpressions.names(helper.parameters()), helper.body());
        js.write(")");
    }

    void plain(JsWriter js, List<String> parameters, Expression body) {
        var statements = statements(body);
        var head = "(" + String.join(", ", parameters) + ") => {";
        if (statements.isEmpty()) {
            js.write(head + "}");
            return;
        }

        js.open(head);
        for (var statement : statements) {
            line(js, statement, false);
        }
        js.dedent().write("}");
    }

    void statement(JsWriter js, Expression expression) {
        switch (expression) {
            case AssignmentExpression assignment -> expressions.write(js, assignment.over(), assignment.expression());
            case UnaryExpression unary when JsExpressions.isStep(unary.operator()) -> expressions.write(js, unary.operand().unchecked(), JsExpressions.stepped(unary));
            case ArithmeticResult result when result.value() instanceof UnaryExpression unary && JsExpressions.isStep(unary.operator()) ->
                    expressions.write(js, unary.operand().unchecked(), new ArithmeticResult(result.type(), JsExpressions.stepped(unary)));
            case JsCall call -> expressions.call(js, call);
            case WidgetCall call -> expressions.call(js, call);
            default -> expressions.value(js, expression);
        }
        js.write(";");
    }

    private void lines(JsWriter js, Expression body, boolean declared) {
        for (var statement : statements(body)) {
            line(js, statement, declared);
        }
    }

    void line(JsWriter js, Expression statement, boolean declared) {
        switch (statement) {
            case LocalDeclaration local when declared -> {
                if (local.value() != null) {
                    js.write(expressions.value(local.variable()) + " = ");
                    expressions.value(js, local.value());
                    js.line(";");
                }
            }
            case LocalDeclaration local -> {
                js.write("let " + expressions.value(local.variable()));
                if (local.value() != null) {
                    js.write(" = ");
                    expressions.value(js, local.value());
                }
                js.line(";");
            }
            case IfStatement condition -> ifStatement(js, condition, (it, body) -> lines(it, body, declared));
            case ReturnStatement returned -> {
                js.write("return");
                if (returned.value() != null) {
                    js.write(" ");
                    expressions.value(js, returned.value());
                }
                js.line(";");
            }
            case TryStatement attempt -> tryStatement(js, attempt, (it, body) -> lines(it, body, declared));
            default -> {
                statement(js, statement);
                js.newLine();
            }
        }
    }

    void ifStatement(JsWriter js, IfStatement condition, BiConsumer<JsWriter, Expression> body) {
        js.write("if (");
        expressions.value(js, condition.condition());
        js.open(") {");
        body.accept(js, condition.then());
        var otherwise = condition.otherwise();
        while (otherwise instanceof IfStatement next && !ServerRuns.has(next.condition())) {
            js.dedent().write("} else if (");
            expressions.value(js, next.condition());
            js.open(") {");
            body.accept(js, next.then());
            otherwise = next.otherwise();
        }
        if (otherwise != null) {
            js.next("} else {");
            body.accept(js, otherwise);
        }
        js.close("}");
    }

    void tryStatement(JsWriter js, TryStatement attempt, BiConsumer<JsWriter, Expression> body) {
        js.open("try {");
        body.accept(js, attempt.body());
        if (attempt.catches().size() == 1) {
            var clause = attempt.catches().getFirst();
            var name = expressions.value(clause.variable());
            js.next("} catch (" + name + ") {");
            js.line("if (!" + caught(name, clause) + ") throw " + name + ";");
            body.accept(js, clause.body());
        } else if (!attempt.catches().isEmpty()) {
            js.next("} catch (error) {");
            for (var clause : attempt.catches()) {
                var test = "if (" + caught("error", clause) + ") {";
                if (clause == attempt.catches().getFirst()) js.open(test); else js.next("} else " + test);
                js.line("const " + expressions.value(clause.variable()) + " = error;");
                body.accept(js, clause.body());
            }
            js.next("} else {");
            js.line("throw error;");
            js.close("}");
        }
        if (attempt.finallyBlock() != null) {
            js.next("} finally {");
            body.accept(js, attempt.finallyBlock());
        }
        js.close("}");
    }

    static List<Expression> statements(Expression body) {
        var statements = new ArrayList<Expression>();
        statements(body, statements);

        return statements;
    }

    private static void statements(Expression body, List<Expression> out) {
        if (body instanceof BlockExpression block) {
            for (var statement : block.statements()) {
                statements(statement, out);
            }
        } else {
            out.add(body);
        }
    }

    private String caught(String error, CatchClause clause) {
        return expressions.runtime(RuntimeName.CAUGHT) + "(" + error + ", " + clause.types().stream()
                .map(JsWriter::string)
                .collect(Collectors.joining(", ", "[", "]")) + ")";
    }
}
