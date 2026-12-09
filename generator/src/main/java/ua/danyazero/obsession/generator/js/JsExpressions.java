package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.CatchClause;
import ua.danyazero.obsession.blueprint.FieldValue;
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
        return switch (expression) {
            case VariableExpression variable -> variable(variable);
            case LiteralExpression literal -> literal(literal);
            case EnumConstantExpression constant -> JsWriter.string(constant.constant());
            case BinaryExpression binary -> binary(binary);
            case UnaryExpression unary -> unary(unary);
            case ConditionExpression condition -> condition(condition);
            case ParenthesisExpression parenthesis -> parenthesis(parenthesis);
            case TruncatingDivide divide -> divide(divide);
            case JavaDouble value -> javaDouble(value);
            case MemberExpression member -> member(member);
            case RecordValue record -> record(record);
            case ListValue list -> listValue(list);
            case RecordPatch patch -> recordPatch(patch);
            case RefRead read -> refRead(read);
            case ListQuery query -> listQuery(query);
            case ListSize size -> listSize(size);
            case CallbackCall call -> callbackCall(call);

            case AssignmentExpression assignment -> assignment(assignment);
            case RefAction action -> refAction(action);
            case ListAdd listAdd -> listAdd(listAdd);
            case HandlerExpression it -> throw lines(it);
            case BlockExpression it -> throw lines(it);
            case LocalDeclaration it -> throw statementOnly(it);
            case IfStatement it -> throw statementOnly(it);
            case ReturnStatement it -> throw statementOnly(it);
            case TryStatement it -> throw statementOnly(it);

            case ElementNode it -> throw markup(it);
            case TextNode it -> throw markup(it);
            case Attribute it -> throw markup(it);
            case StyleVariable it -> throw markup(it);
            case EventAttribute it -> throw markup(it);
            case EachNode it -> throw markup(it);
            case LetExpression it -> throw markup(it);
            case ComponentReference it -> throw markup(it);
            case SlotExpression it -> throw markup(it);
            case ErrorExpression ignored -> throw new IllegalArgumentException("The input has an error expression, but the linker must not give one to the generator");
        };
    }

    public String statement(Expression expression) {
        return switch (expression) {
            case AssignmentExpression assignment -> write(assignment.over(), value(assignment.expression())) + ";";
            case UnaryExpression unary when isStep(unary.operator()) -> write(unary.operand(), value(unary.operand()) + (isIncrement(unary.operator()) ? " + 1" : " - 1")) + ";";
            default -> value(expression) + ";";
        };
    }

    public void handler(JsWriter js, String before, HandlerExpression handler, String after) {
        var head = before + handler.parameters().stream()
                .map(it -> JsNames.local(it.name()))
                .collect(Collectors.joining(", ", "(", ") => {"));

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

    private void lines(JsWriter js, Expression body) {
        var statements = new ArrayList<Expression>();
        statements(body, statements);
        for (var statement : statements) {
            line(js, statement);
        }
    }

    private void line(JsWriter js, Expression statement) {
        switch (statement) {
            case CallbackCall call when call.callback() instanceof HandlerExpression callee ->
                    handler(js, "(", callee, ")" + arguments(call) + ";");
            case LocalDeclaration local -> js.line("let " + value(local.variable())
                    + (local.value() == null ? "" : " = " + value(local.value())) + ";");
            case IfStatement condition -> ifStatement(js, condition);
            case ReturnStatement ignored -> js.line("return;");
            case TryStatement attempt -> tryStatement(js, attempt);
            default -> js.line(statement(statement));
        }
    }

    private void ifStatement(JsWriter js, IfStatement condition) {
        js.open("if (" + value(condition.condition()) + ") {");
        lines(js, condition.then());
        var otherwise = condition.otherwise();
        while (otherwise instanceof IfStatement next) {
            js.next("} else if (" + value(next.condition()) + ") {");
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

    private String caught(String error, CatchClause clause) {
        return runtime(RuntimeName.CAUGHT) + "(" + error + ", " + clause.types().stream()
                .map(JsWriter::string)
                .collect(Collectors.joining(", ", "[", "]")) + ")";
    }

    public String source(Expression list) {
        return field(list).orElseGet(() -> value(list));
    }

    private String listValue(ListValue list) {
        return list.items().stream()
                .map(this::value)
                .collect(Collectors.joining(", ", "[", "]"));
    }

    private String callbackCall(CallbackCall call) {
        if (is(call.callback(), VariableKind.PROP)) {
            return value(call.callback()) + arguments(call);
        }

        throw new IllegalArgumentException("Only a callback prop or a handler can be called, but the call is " + call);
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

    private String binary(BinaryExpression binary) {
        var operator = switch (binary.kind()) {
            case EQUAL -> "===";
            case NOT_EQUAL -> "!==";
            default -> binary.kind().symbol();
        };

        return value(binary.left()) + " " + operator + " " + value(binary.right());
    }

    private String unary(UnaryExpression unary) {
        return switch (unary.operator()) {
            case NOT -> "!" + value(unary.operand());
            case NEGATE -> {
                var operand = value(unary.operand());
                yield operand.startsWith("-") ? "- " + operand : "-" + operand;
            }
            case PREFIX_INCREMENT, PREFIX_DECREMENT,
                 POSTFIX_INCREMENT, POSTFIX_DECREMENT -> step(unary);
        };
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

    private String assignment(AssignmentExpression assignment) {
        var over = assignment.over();
        var value = value(assignment.expression());
        if (is(over, VariableKind.STATE)) {
            return runtime(RuntimeName.SET_VALUE) + "(" + signal(over) + ", " + value + ")";
        }

        return write(over, value);
    }

    private String refAction(RefAction action) {
        var ref = value(action.ref());

        return switch (action.kind()) {
            case PATCH -> ref + ".patch(" +fields("{ ", action.changes()) + ")";
            case REPLACE -> ref + ".replace(" + value(action.value()) + ")";
            case REMOVE -> ref + ".remove()";
        };
    }

    private String listAdd(ListAdd add) {
        return stateList(add.list()) + ".add(" + value(add.value()) + ")";
    }

    private String stateList(Expression list) {
        if (is(list, VariableKind.STATE)) return signal(list);

        throw new IllegalArgumentException("Only a @State list can change, but the list is " + list);
    }

    private String condition(ConditionExpression condition) {
        return value(condition.condition()) + " ? " + value(condition.left()) + " : " + value(condition.right());
    }

    private String parenthesis(ParenthesisExpression parenthesis) {
        return "(" + value(parenthesis.expression()) + ")";
    }

    private String divide(TruncatingDivide divide) {
        return "Math.trunc(" + value(divide.left()) + " / " + value(divide.right()) + ")";
    }

    private String javaDouble(JavaDouble number) {
        return runtime(RuntimeName.FORMAT_DOUBLE) + "(" + value(number.value()) + ")";
    }

    private String member(MemberExpression member) {
        return value(member.of().parenthesized()) + "." + member.member();
    }

    private String record(RecordValue record) {
        return fields("{ ", record.fields());
    }

    private String recordPatch(RecordPatch patch) {
        return fields("{ ..." + value(patch.base()) + ", ", patch.changes());
    }

    private String refRead(RefRead read) {
        var ref = value(read.ref());
        return switch (read.facet()) {
            case VALUE -> ref + ".value()";
            case INDEX -> ref + ".index()";
            case FIRST -> ref + ".first()";
            case LAST -> ref + ".last()";
        };
    }

    private String listQuery(ListQuery query) {
        return query.stages().stream()
                .map(this::stage)
                .collect(Collectors.joining(", ", runtime(RuntimeName.QUERY) + "(" + list(query.root()) + ", [", "])"));
    }

    private String listSize(ListSize size) {
        var list = size.list();
        if (isNeverNull(list)) {
            return value(list) + ".length";
        }
        return field(list)
                .map(it -> it + ".length")
                .orElseGet(() -> "(" + value(list) + " ?? []).length");
    }

    public String list(Expression list) {
        if (isNeverNull(list)) return value(list);

        return field(list).orElseGet(() -> value(list) + " ?? []");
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

    private String write(Expression over, String value) {
        if (is(over, VariableKind.STATE)) return signal(over) + "(" + value + ")";
        if (is(over, VariableKind.LOCAL)) return value(over) + " = " + value;

        throw notWritable(over);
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

    private String stage(ListStage listStage) {
        return switch (listStage) {
            case ListStage.Where where -> runtime(RuntimeName.WHERE) + "((" + JsNames.local(where.item().name()) + ") => " + value(where.predicate()) + ")";
            case ListStage.SortedBy sorted -> runtime(RuntimeName.SORTED_BY) + "(" + JsWriter.string(sorted.field()) + ")";
            case ListStage.Reversed ignored -> runtime(RuntimeName.REVERSED);
        };
    }

    private String fields(String head, List<FieldValue> fields) {
        if (fields.isEmpty()) return "{}";

        return fields.stream()
                .map(it -> it.field() + ": " + value(it.value()))
                .collect(Collectors.joining(", ", head, " }"));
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

    private String arguments(CallbackCall call) {
        return call.arguments().stream()
                .map(this::value)
                .collect(Collectors.joining(", ", "(", ")"));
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

    private static IllegalArgumentException statementOnly(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is a statement, and it has no value: " + expression);
    }

    private static IllegalArgumentException markup(Expression expression) {
        return new IllegalArgumentException(expression.getClass().getSimpleName() + " is markup, and the unit printer prints it, not the expression printer: " + expression);
    }
}
