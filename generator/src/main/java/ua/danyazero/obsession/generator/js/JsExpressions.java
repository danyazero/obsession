package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.CatchClause;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.generator.names.JsNames;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class JsExpressions {

    private final Imports imports;

    public JsExpressions(Imports imports) {
        this.imports = imports;
    }

    public String value(Expression expression) {
        var js = new JsWriter();
        value(js, expression);

        return js.text();
    }

    public String statement(Expression expression) {
        var js = new JsWriter();
        statement(js, expression);

        return js.text();
    }

    public void handler(JsWriter js, String before, HandlerExpression handler, String after) {
        var head = before + parameters(handler) + " => {";

        var statements = new ArrayList<Expression>();
        statements(handler.body(), statements);

        if (statements.isEmpty()) {
            js.line(head + "}" + after);
            return;
        }

        js.open(head);
        js.line(runtime(RuntimeName.START_BATCH) + "();");
        js.open("try {");
        for (var statement : statements) {
            line(js, statement);
        }
        js.next("} finally {");
        js.line(runtime(RuntimeName.END_BATCH) + "();");
        js.close("}");
        js.close("}" + after);
    }

    public String source(Expression list) {
        return field(list).orElseGet(() -> value(list));
    }

    private void value(JsWriter js, Expression expression) {
        switch (expression) {
            case VariableExpression variable -> js.write(variable(variable));
            case LiteralExpression literal -> js.write(literal(literal));
            case EnumConstantExpression constant -> js.write(JsWriter.string(constant.constant()));
            case BinaryExpression binary -> binary(js, binary);
            case UnaryExpression unary -> unary(js, unary);
            case ConditionExpression condition -> condition(js, condition);
            case ParenthesisExpression parenthesis -> parenthesis(js, parenthesis);
            case TruncatingDivide divide -> divide(js, divide);
            case JavaDouble value -> javaDouble(js, value);
            case MemberExpression member -> member(js, member);
            case RecordValue record -> record(js, record);
            case ListValue list -> listValue(js, list);
            case RecordPatch patch -> recordPatch(js, patch);
            case RefRead read -> refRead(js, read);
            case ListQuery query -> listQuery(js, query);
            case ListSize size -> listSize(js, size);
            case CallbackCall call -> callbackCall(js, call);

            case AssignmentExpression assignment -> assignment(js, assignment);
            case RefAction action -> refAction(js, action);
            case ListAdd listAdd -> listAdd(js, listAdd);
            case HandlerExpression it -> throw lines(it);
            case BlockExpression it -> throw lines(it);
            case LocalDeclaration it -> throw statementOnly(it);
            case IfStatement it -> throw statementOnly(it);
            case ReturnStatement it -> throw statementOnly(it);
            case TryStatement it -> throw statementOnly(it);
            case ServerRun it -> throw serverRun(it);

            case ElementNode it -> throw markup(it);
            case TextNode it -> throw markup(it);
            case HeadNode it -> throw markup(it);
            case Attribute it -> throw markup(it);
            case StyleVariable it -> throw markup(it);
            case EventAttribute it -> throw markup(it);
            case EachNode it -> throw markup(it);
            case LetExpression it -> throw markup(it);
            case ComponentReference it -> throw markup(it);
            case SlotExpression it -> throw markup(it);
            case ErrorExpression ignored -> throw new IllegalArgumentException("The input has an error expression, but the linker must not give one to the generator");
        }
    }

    private void statement(JsWriter js, Expression expression) {
        switch (expression) {
            case AssignmentExpression assignment -> write(js, assignment.over(), assignment.expression());
            case UnaryExpression unary when isStep(unary.operator()) -> write(js, unary.operand(), stepped(unary));
            default -> value(js, expression);
        }
        js.write(";");
    }

    private void lines(JsWriter js, Expression body) {
        var statements = new ArrayList<Expression>();
        statements(body, statements);
        for (var statement : statements) {
            line(js, statement);
        }
    }

    private void line(JsWriter js, Expression statement) {
        switch (statement) {
            case LocalDeclaration local -> {
                js.write("let " + value(local.variable()));
                if (local.value() != null) {
                    js.write(" = ");
                    value(js, local.value());
                }
                js.line(";");
            }
            case IfStatement condition -> ifStatement(js, condition);
            case ReturnStatement returned -> {
                js.write("return");
                if (returned.value() != null) {
                    js.write(" ");
                    value(js, returned.value());
                }
                js.line(";");
            }
            case TryStatement attempt -> tryStatement(js, attempt);
            default -> {
                statement(js, statement);
                js.newLine();
            }
        }
    }

    private void ifStatement(JsWriter js, IfStatement condition) {
        js.write("if (");
        value(js, condition.condition());
        js.open(") {");
        lines(js, condition.then());
        var otherwise = condition.otherwise();
        while (otherwise instanceof IfStatement next) {
            js.dedent().write("} else if (");
            value(js, next.condition());
            js.open(") {");
            lines(js, next.then());
            otherwise = next.otherwise();
        }
        if (otherwise != null) {
            js.next("} else {");
            lines(js, otherwise);
        }
        js.close("}");
    }

    private void tryStatement(JsWriter js, TryStatement attempt) {
        js.open("try {");
        lines(js, attempt.body());
        if (attempt.catches().size() == 1) {
            var clause = attempt.catches().getFirst();
            var name = value(clause.variable());
            js.next("} catch (" + name + ") {");
            js.line("if (!" + caught(name, clause) + ") throw " + name + ";");
            lines(js, clause.body());
        } else if (!attempt.catches().isEmpty()) {
            js.next("} catch (error) {");
            for (var clause : attempt.catches()) {
                var test = "if (" + caught("error", clause) + ") {";
                if (clause == attempt.catches().getFirst()) js.open(test); else js.next("} else " + test);
                js.line("const " + value(clause.variable()) + " = error;");
                lines(js, clause.body());
            }
            js.next("} else {");
            js.line("throw error;");
            js.close("}");
        }
        if (attempt.finallyBlock() != null) {
            js.next("} finally {");
            lines(js, attempt.finallyBlock());
        }
        js.close("}");
    }

    private void listValue(JsWriter js, ListValue list) {
        js.write("[");
        for (int i = 0; i < list.items().size(); i++) {
            if (i > 0) js.write(", ");
            value(js, list.items().get(i));
        }
        js.write("]");
    }

    private void callbackCall(JsWriter js, CallbackCall call) {
        if (is(call.callback(), VariableKind.PROP)) {
            js.write(value(call.callback()));
            arguments(js, call);
            return;
        }
        if (call.callback() instanceof HandlerExpression helper) {
            inlined(js, helper, call);
            return;
        }

        throw new IllegalArgumentException("Only a callback prop or a handler can be called, but the call is " + call);
    }

    private void inlined(JsWriter js, HandlerExpression helper, CallbackCall call) {
        var statements = new ArrayList<Expression>();
        statements(helper.body(), statements);
        var head = "(" + parameters(helper) + " => {";
        if (statements.isEmpty()) {
            js.write(head + "})");
        } else {
            js.open(head);
            for (var statement : statements) {
                line(js, statement);
            }
            js.dedent().write("})");
        }
        arguments(js, call);
    }

    private String variable(VariableExpression variable) {
        return switch (variable.kind()) {
            case STATE -> JsNames.state(variable.name()) + "()";
            case REACTIVE_PROP -> "p." + variable.name() + "()";
            case PROP -> "p." + variable.name();
            case LOCAL, EVENT, LOOP_ITEM -> JsNames.local(variable.name());
            case DERIVED -> JsNames.local(variable.name()) + "()";
            case FIELD -> throw new IllegalArgumentException("The browser cannot read the field '" + variable.name() + "', because it is not state and not a prop");
        };
    }

    private String literal(LiteralExpression literal) {
        var value = literal.value();
        return switch (literal.kind()) {
            case NULL -> "null";
            case BOOLEAN, INT, LONG -> String.valueOf(value);
            case DOUBLE -> doubleLiteral((Double) value);
            case STRING -> JsWriter.string(String.valueOf(value));
        };
    }

    private void binary(JsWriter js, BinaryExpression binary) {
        var operator = switch (binary.kind()) {
            case EQUAL -> "===";
            case NOT_EQUAL -> "!==";
            default -> binary.kind().symbol();
        };

        value(js, binary.left());
        js.write(" " + operator + " ");
        value(js, binary.right());
    }

    private void unary(JsWriter js, UnaryExpression unary) {
        switch (unary.operator()) {
            case NOT -> {
                js.write("!");
                value(js, unary.operand());
            }
            case NEGATE -> {
                js.write(startsWithMinus(unary.operand()) ? "- " : "-");
                value(js, unary.operand());
            }
            case PREFIX_INCREMENT, PREFIX_DECREMENT,
                 POSTFIX_INCREMENT, POSTFIX_DECREMENT -> js.write(step(unary));
        }
    }

    private void assignment(JsWriter js, AssignmentExpression assignment) {
        var over = assignment.over();
        if (is(over, VariableKind.STATE)) {
            js.write(runtime(RuntimeName.SET_VALUE) + "(" + signal(over) + ", ");
            value(js, assignment.expression());
            js.write(")");
            return;
        }

        write(js, over, assignment.expression());
    }

    private void refAction(JsWriter js, RefAction action) {
        value(js, action.ref());
        switch (action.kind()) {
            case PATCH -> {
                js.write(".patch(");
                object(js, action.changes());
                js.write(")");
            }
            case REPLACE -> {
                js.write(".replace(");
                value(js, action.value());
                js.write(")");
            }
            case REMOVE -> js.write(".remove()");
        }
    }

    private void listAdd(JsWriter js, ListAdd add) {
        js.write(stateList(add.list()) + ".add(");
        value(js, add.value());
        js.write(")");
    }

    private String stateList(Expression list) {
        if (is(list, VariableKind.STATE)) return signal(list);

        throw new IllegalArgumentException("Only a @State list can change, but the list is " + list);
    }

    private void condition(JsWriter js, ConditionExpression condition) {
        value(js, condition.condition());
        js.write(" ? ");
        value(js, condition.left());
        js.write(" : ");
        value(js, condition.right());
    }

    private void parenthesis(JsWriter js, ParenthesisExpression parenthesis) {
        js.write("(");
        value(js, parenthesis.expression());
        js.write(")");
    }

    private void divide(JsWriter js, TruncatingDivide divide) {
        js.write("Math.trunc(");
        value(js, divide.left());
        js.write(" / ");
        value(js, divide.right());
        js.write(")");
    }

    private void javaDouble(JsWriter js, JavaDouble number) {
        js.write(runtime(RuntimeName.FORMAT_DOUBLE) + "(");
        value(js, number.value());
        js.write(")");
    }

    private void member(JsWriter js, MemberExpression member) {
        value(js, member.of().parenthesized());
        js.write("." + member.member());
    }

    private void record(JsWriter js, RecordValue record) {
        object(js, record.fields());
    }

    private void recordPatch(JsWriter js, RecordPatch patch) {
        if (patch.changes().isEmpty()) {
            js.write("{}");
            return;
        }

        js.write("{ ...");
        value(js, patch.base());
        js.write(", ");
        fields(js, patch.changes());
        js.write(" }");
    }

    private void refRead(JsWriter js, RefRead read) {
        value(js, read.ref());
        js.write(switch (read.facet()) {
            case VALUE -> ".value()";
            case INDEX -> ".index()";
            case FIRST -> ".first()";
            case LAST -> ".last()";
        });
    }

    private void listQuery(JsWriter js, ListQuery query) {
        js.write(runtime(RuntimeName.QUERY) + "(");
        list(js, query.root());
        js.write(", [");
        for (int i = 0; i < query.stages().size(); i++) {
            if (i > 0) js.write(", ");
            stage(js, query.stages().get(i));
        }
        js.write("])");
    }

    private void listSize(JsWriter js, ListSize size) {
        var list = size.list();
        if (isNeverNull(list)) {
            value(js, list);
            js.write(".length");
            return;
        }

        var field = field(list);
        if (field.isPresent()) {
            js.write(field.get() + ".length");
            return;
        }

        js.write("(");
        value(js, list);
        js.write(" ?? []).length");
    }

    public String list(Expression list) {
        var js = new JsWriter();
        list(js, list);

        return js.text();
    }

    private void list(JsWriter js, Expression list) {
        if (isNeverNull(list)) {
            value(js, list);
            return;
        }

        var field = field(list);
        if (field.isPresent()) {
            js.write(field.get());
            return;
        }

        value(js, list);
        js.write(" ?? []");
    }

    private void write(JsWriter js, Expression over, Expression value) {
        if (is(over, VariableKind.STATE)) {
            js.write(signal(over) + "(");
            value(js, value);
            js.write(")");
            return;
        }
        if (is(over, VariableKind.LOCAL)) {
            js.write(value(over) + " = ");
            value(js, value);
            return;
        }

        throw notWritable(over);
    }

    private String step(UnaryExpression unary) {
        var operand = unary.operand();
        var prefix = unary.operator() == UnaryOperator.PREFIX_INCREMENT
                     || unary.operator() == UnaryOperator.PREFIX_DECREMENT;

        if (is(operand, VariableKind.STATE)) {
            var delta = isIncrement(unary.operator()) ? "1" : "-1";

            return runtime(prefix ? RuntimeName.PRE_STEP : RuntimeName.POST_STEP) + "(" + signal(operand) + ", " + delta + ")";
        }

        if (is(operand, VariableKind.LOCAL)) {
            var symbol = unary.operator().symbol();

            return prefix ? symbol + value(operand) : value(operand) + symbol;
        }

        throw notWritable(operand);
    }

    private void stage(JsWriter js, ListStage listStage) {
        switch (listStage) {
            case ListStage.Where where -> {
                js.write(runtime(RuntimeName.WHERE) + "((" + JsNames.local(where.item().name()) + ") => ");
                value(js, where.predicate());
                js.write(")");
            }
            case ListStage.SortedBy sorted -> js.write(runtime(RuntimeName.SORTED_BY) + "(" + JsWriter.string(sorted.field()) + ")");
            case ListStage.Reversed ignored -> js.write(runtime(RuntimeName.REVERSED));
        }
    }

    private static Expression stepped(UnaryExpression step) {
        var operator = isIncrement(step.operator()) ? BinaryOperator.ADD : BinaryOperator.SUBTRACT;

        return new BinaryExpression(step.operand(), operator, new LiteralExpression(1, LiteralKind.INT, step.position()), step.position());
    }

    private void statements(Expression body, List<Expression> out) {
        if (body instanceof BlockExpression block) {
            for (var statement : block.statements()) {
                statements(statement, out);
            }
        } else {
            out.add(body);
        }
    }

    private static String parameters(HandlerExpression handler) {
        return handler.parameters().stream()
                .map(it -> JsNames.local(it.name()))
                .collect(Collectors.joining(", ", "(", ")"));
    }

    private void arguments(JsWriter js, CallbackCall call) {
        js.write("(");
        for (int i = 0; i < call.arguments().size(); i++) {
            if (i > 0) js.write(", ");
            value(js, call.arguments().get(i));
        }
        js.write(")");
    }

    private void fields(JsWriter js, List<FieldValue> fields) {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) js.write(", ");
            js.write(fields.get(i).field() + ": ");
            value(js, fields.get(i).value());
        }
    }

    private Optional<String> field(Expression list) {
        var path = new ArrayList<String>();
        var of = list;
        while (of instanceof MemberExpression member) {
            path.addFirst(JsWriter.string(member.member()));
            of = member.of();
        }
        if (path.isEmpty() || !(of instanceof RefRead read) || read.facet() != RefFacet.VALUE) return Optional.empty();

        return Optional.of(runtime(RuntimeName.FIELD) + "(" + value(read.ref()) + ", " + String.join(", ", path) + ")");
    }

    private void object(JsWriter js, List<FieldValue> fields) {
        if (fields.isEmpty()) {
            js.write("{}");
            return;
        }

        js.write("{ ");
        fields(js, fields);
        js.write(" }");
    }

    private String doubleLiteral(Double value) {
        if (Double.isNaN(value)) return "NaN";
        if (Double.isInfinite(value)) {
            return value > 0
                    ? "Infinity"
                    : "-Infinity";
        }

        return Double.toString(value);
    }

    private String runtime(RuntimeName name) {
        return imports.runtime(name);
    }

    private String signal(Expression state) {
        if (state instanceof VariableExpression variable) {
            return JsNames.state(variable.name());
        }

        throw new IllegalArgumentException();
    }

    private String caught(String error, CatchClause clause) {
        return runtime(RuntimeName.CAUGHT) + "(" + error + ", " + clause.types().stream()
                .map(JsWriter::string)
                .collect(Collectors.joining(", ", "[", "]")) + ")";
    }

    private boolean startsWithMinus(Expression operand) {
        return switch (operand) {
            case LiteralExpression literal -> literal(literal).startsWith("-");
            case UnaryExpression unary -> unary.operator() == UnaryOperator.NEGATE
                                          || unary.operator() == UnaryOperator.PREFIX_DECREMENT && is(unary.operand(), VariableKind.LOCAL);
            case BinaryExpression binary -> startsWithMinus(binary.left());
            case ConditionExpression condition -> startsWithMinus(condition.condition());
            default -> false;
        };
    }

    private boolean is(Expression over, VariableKind kind) {
        return over instanceof VariableExpression variable && variable.kind() == kind;
    }

    private static boolean isStep(UnaryOperator operator) {
        return operator != UnaryOperator.NOT && operator != UnaryOperator.NEGATE;
    }

    private boolean isNeverNull(Expression list) {
        return list instanceof ListQuery || is(list, VariableKind.STATE) || is(list, VariableKind.DERIVED);
    }

    private static boolean isIncrement(UnaryOperator operator) {
        return operator == UnaryOperator.PREFIX_INCREMENT || operator == UnaryOperator.POSTFIX_INCREMENT;
    }

    private static IllegalArgumentException notWritable(Expression over) {
        return new IllegalArgumentException("A handler can write only state or a local variable, but it writes " + over);
    }

    private static IllegalArgumentException lines(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " has more than one line, and the printer writes it with handler(...): " + expression);
    }

    private static IllegalArgumentException serverRun(ServerRun run) {
        return new IllegalArgumentException("The printer does not print a server run: " + run);
    }

    private static IllegalArgumentException statementOnly(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is a statement, and it has no value: " + expression);
    }

    private static IllegalArgumentException markup(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is markup, and the unit printer prints it, not the expression printer: " + expression);
    }
}
