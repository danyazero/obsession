package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.ListEnd;
import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.RunArgument;
import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.generator.names.JsNames;

import java.util.List;
import java.util.stream.Collectors;

public class JsExpressions {

    private final Imports imports;
    private final JsStatements statements;
    private final JsLists lists;
    private final Functions functions = new Functions();

    public JsExpressions(Imports imports) {
        this.imports = imports;
        this.statements = new JsStatements(this);
        this.lists = new JsLists(this);
    }

    public String value(Expression expression) {
        var js = new JsWriter();
        value(js, expression);

        return js.text();
    }

    public String statement(Expression expression) {
        var js = new JsWriter();
        statements.statement(js, expression);

        return js.text();
    }

    String arrowBody(Expression expression) {
        var body = value(expression);

        return body.startsWith("{") ? "(" + body + ")" : body;
    }

    void arrowBody(JsWriter js, Expression expression) {
        var isObject = value(expression).startsWith("{");
        if (isObject) js.write("(");
        value(js, expression);
        if (isObject) js.write(")");
    }

    void method(JsWriter js, ComponentMethodCall call) {
        js.write("const " + JsNames.method(call.name()) + " = ");
        statements.plain(js, names(call.method().parameters()), call.method().body());
        js.line(";");
    }

    void functions(JsWriter js) {
        functions.print(js, statements);
    }

    void write(JsWriter js, Expression over, Expression value) {
        if (over instanceof ItemPlace place) {
            writeItemPlace(js, place, value);
            return;
        }
        if (isSignal(over)) {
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

    void value(JsWriter js, Expression expression) {
        switch (expression) {
            case VariableExpression variable -> js.write(variable(variable));
            case LiteralExpression literal -> js.write(literal(literal));
            case EnumConstantExpression constant -> js.write(JsWriter.string(constant.constant()));
            case SharedConstant constant -> js.write("u.constant(" + JsWriter.string(constant.key()) + ")");
            case BinaryExpression binary -> binary(js, binary);
            case UnaryExpression unary -> unary(js, unary);
            case ConditionExpression condition -> condition(js, condition);
            case ParenthesisExpression parenthesis -> parenthesis(js, parenthesis);
            case TruncatingDivide divide -> divide(js, divide);
            case IntegralRemainder remainder -> remainder(js, remainder);
            case JavaDouble value -> javaDouble(js, value);
            case JavaFloat value -> javaFloat(js, value);
            case NonNull check -> nonNull(js, check);
            case NumericCast cast -> cast(js, cast);
            case ArithmeticResult result -> arithmeticResult(js, result);
            case MemberExpression member -> member(js, member);
            case RecordValue record -> record(js, record);
            case ListValue list -> array(js, list.items());
            case RecordPatch patch -> recordPatch(js, patch);
            case RefRead read -> refRead(js, read);
            case ItemPlace place -> value(js, place.read());
            case ListQuery query -> lists.query(js, query);
            case ListSize size -> lists.size(js, size);
            case ListSnapshot snapshot -> value(js, snapshot.list());
            case ListSum sum -> lists.sum(js, sum);
            case CallbackCall call -> callbackCall(js, call);
            case ComponentMethodCall call -> {
                js.write(JsNames.method(call.name()));
                arguments(js, call.arguments());
            }
            case FunctionCall call -> functionCall(js, call);
            case CallbackReference reference -> nonNull(js, new NonNull(reference.callback()));
            case StandardCall call -> standardCall(js, call);
            case JsCall call -> {
                call(js, call);
                js.write(" ?? null");
            }
            case WidgetRead read -> js.write(JsNames.widget(read.widget()) + ".get()");
            case WidgetCall call -> {
                call(js, call);
                js.write(" ?? null");
            }

            case AssignmentExpression assignment -> assignment(js, assignment);
            case RefAction action -> refAction(js, action);
            case ListAdd listAdd -> listAdd(js, listAdd);
            case ListClear clear -> js.write(stateList(clear.list()) + ".clear()");
            case ListRemoveIf remove -> listRemoveIf(js, remove);
            case HandlerExpression handler -> statements.function(js, handler);
            case BlockExpression it -> throw lines(it);
            case LocalDeclaration it -> throw statementOnly(it);
            case IfStatement it -> throw statementOnly(it);
            case ReturnStatement it -> throw statementOnly(it);
            case TryStatement it -> throw statementOnly(it);
            case ServerRun run -> js.write(ServerCalls.result(run) + ".value");
            case StatusExpression status -> status(js, status);
            case QueryData data -> js.write(JsNames.query(data.query()) + ".data()");
            case QueryRefetch refetch -> js.write(JsNames.query(refetch.query()) + ".refetch()");

            case ElementNode it -> throw markup(it);
            case TextNode it -> throw markup(it);
            case HeadNode it -> throw markup(it);
            case Attribute it -> throw markup(it);
            case StyleVariable it -> throw markup(it);
            case EventAttribute it -> throw markup(it);
            case WidgetMount it -> throw markup(it);
            case EachNode it -> throw markup(it);
            case LetExpression it -> throw markup(it);
            case ComponentReference it -> throw markup(it);
            case SlotExpression it -> throw markup(it);
            case ErrorExpression ignored -> throw new IllegalArgumentException("The input has an error expression, but the linker must not give one to the generator");
        }
    }

    String inputs(List<RunArgument> arguments) {
        if (arguments.isEmpty()) return "() => ({})";

        return arguments.stream()
                .map(it -> it.key() + ": " + value(it.value()))
                .collect(Collectors.joining(", ", "() => ({ ", " })"));
    }

    static Expression stepped(UnaryExpression step) {
        var operator = isIncrement(step.operator()) ? BinaryOperator.ADD : BinaryOperator.SUBTRACT;

        return new BinaryExpression(step.operand(), operator, new LiteralExpression(1, LiteralKind.INT, step.position()), step.position());
    }

    static String parameters(HandlerExpression handler) {
        return "(" + String.join(", ", names(handler.parameters())) + ")";
    }

    static List<String> names(List<VariableExpression> parameters) {
        return parameters.stream()
                .map(it -> JsNames.local(it.name()))
                .toList();
    }

    JsStatements statements() {
        return statements;
    }

    JsLists lists() {
        return lists;
    }

    String runtime(RuntimeName name) {
        return imports.runtime(name);
    }

    String signal(Expression place) {
        if (place instanceof ItemPlace item) {
            return itemPlace(item);
        }
        if (place instanceof VariableExpression variable) {
            switch (variable.kind()) {
                case STATE -> {
                    return JsNames.state(variable.name());
                }
                case BOUND -> {
                    return "p." + variable.name();
                }
                default -> { }
            }
        }

        throw new IllegalArgumentException("Only a @State field, a @Bound field or a component of a row item has a signal, but the place is " + place);
    }

    static boolean isStep(UnaryOperator operator) {
        return operator != UnaryOperator.NOT && operator != UnaryOperator.NEGATE;
    }

    boolean isSignal(Expression place) {
        return place instanceof ItemPlace || is(place, VariableKind.STATE) || is(place, VariableKind.BOUND);
    }

    private void writeItemPlace(JsWriter js, ItemPlace place, Expression value) {
        value(js, place.ref());
        if (place.path().isEmpty()) {
            js.write(".replace(");
            value(js, value);
            js.write(")");
            return;
        }

        js.write(".patch(");
        patch(js, place, 0, value);
        js.write(")");
    }

    private void patch(JsWriter js, ItemPlace place, int depth, Expression value) {
        js.write("{ ");
        if (depth > 0) {
            js.write("...");
            value(js, place.holder(depth));
            js.write(", ");
        }

        js.write(place.path().get(depth) + ": ");
        if (depth == place.path().size() - 1) {
            value(js, value);
        } else {
            patch(js, place, depth + 1, value);
        }
        js.write(" }");
    }

    private String itemPlace(ItemPlace place) {
        var arguments = new StringBuilder(value(place.ref()));
        for (var component : place.path()) {
            arguments.append(", ").append(JsWriter.string(component));
        }

        return runtime(RuntimeName.ITEM_PLACE) + "(" + arguments + ")";
    }

    void array(JsWriter js, List<Expression> items) {
        js.write("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) js.write(", ");
            value(js, items.get(i));
        }
        js.write("]");
    }

    private void functionCall(JsWriter js, FunctionCall call) {
        js.write(functions.name(call));
        if (!Functions.readsConstants(call)) {
            arguments(js, call.arguments());
            return;
        }

        js.write("(u");
        for (var argument : call.arguments()) {
            js.write(", ");
            value(js, argument);
        }
        js.write(")");
    }

    private void callbackCall(JsWriter js, CallbackCall call) {
        if (is(call.callback(), VariableKind.PROP) || call.callback() instanceof CallbackReference || LiteralExpression.isNull(call.callback())) {
            js.write(value(call.callback()));
            arguments(js, call.arguments());
            return;
        }
        if (call.callback() instanceof HandlerExpression helper) {
            inlined(js, helper, call);
            return;
        }

        throw new IllegalArgumentException("Only a callback prop or a handler can be called, but the call is " + call);
    }

    private void inlined(JsWriter js, HandlerExpression helper, CallbackCall call) {
        if (ServerRuns.isAsynchronous(call)) {
            js.write(ServerCalls.result(call));
            return;
        }
        statements.helper(js, helper);
        arguments(js, call.arguments());
    }

    private String variable(VariableExpression variable) {
        return switch (variable.kind()) {
            case STATE -> JsNames.state(variable.name()) + "()";
            case REACTIVE_PROP -> "p." + variable.name() + "()";
            case PROP -> "p." + variable.name();
            case LOCAL, EVENT, LOOP_ITEM -> JsNames.local(variable.name());
            case DERIVED -> JsNames.local(variable.name()) + "()";
            case FIELD -> throw new IllegalArgumentException("The browser cannot read the field '" + variable.name() + "', because it is not state and not a prop");
            case BOUND -> signal(variable) + "()";
        };
    }

    private String literal(LiteralExpression literal) {
        var value = literal.value();
        return switch (literal.kind()) {
            case NULL -> "null";
            case BOOLEAN, INT, LONG -> String.valueOf(value);
            case FLOAT -> doubleLiteral(((Float) value).doubleValue());
            case DOUBLE -> doubleLiteral((Double) value);
            case CHAR, STRING -> JsWriter.string(String.valueOf(value));
        };
    }

    private void binary(JsWriter js, BinaryExpression binary) {
        var operator = switch (binary.kind()) {
            case EQUAL -> "===";
            case NOT_EQUAL -> "!==";
            default -> binary.kind().symbol();
        };

        operand(js, binary.left());
        js.write(" " + operator + " ");
        operand(js, binary.right());
    }

    private void operand(JsWriter js, Expression operand) {
        if (!needsParentheses(operand)) {
            value(js, operand);
            return;
        }

        js.write("(");
        value(js, operand);
        js.write(")");
    }

    private void unary(JsWriter js, UnaryExpression unary) {
        switch (unary.operator()) {
            case NOT -> {
                js.write("!");
                operand(js, unary.operand());
            }
            case NEGATE -> {
                js.write(startsWithMinus(unary.operand()) ? "- " : "-");
                operand(js, unary.operand());
            }
            case PREFIX_INCREMENT, PREFIX_DECREMENT,
                 POSTFIX_INCREMENT, POSTFIX_DECREMENT -> js.write(step(unary));
        }
    }

    private void assignment(JsWriter js, AssignmentExpression assignment) {
        var over = assignment.over();
        if (isSignal(over)) {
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
        js.write(stateList(add.list()) + (add.end() == ListEnd.FIRST ? ".addFirst(" : ".add("));
        value(js, add.value());
        js.write(")");
    }

    private void listRemoveIf(JsWriter js, ListRemoveIf remove) {
        js.write(stateList(remove.list()) + ".removeIf((" + JsNames.local(remove.where().item().name()) + ") => ");
        js.write(arrowBody(remove.where().predicate()));
        js.write(")");
    }

    private String stateList(Expression list) {
        if (is(list, VariableKind.STATE)) return signal(list);
        if (list instanceof QueryData data) return JsNames.query(data.query()) + ".data";

        throw new IllegalArgumentException("Only a @State list or the list of a query can change, but the list is " + list);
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
        integral(js, RuntimeName.INT_DIVIDE, divide.left(), divide.right());
    }

    private void remainder(JsWriter js, IntegralRemainder remainder) {
        integral(js, RuntimeName.INT_REMAINDER, remainder.left(), remainder.right());
    }

    private void integral(JsWriter js, RuntimeName helper, Expression left, Expression right) {
        js.write(runtime(helper) + "(");
        value(js, argument(left));
        js.write(", ");
        value(js, argument(right));
        js.write(")");
    }

    private void cast(JsWriter js, NumericCast cast) {
        switch (CastForm.of(cast)) {
            case VALUE -> value(js, cast.value());
            case TO_INT -> helper(js, RuntimeName.TO_INT, List.of(argument(cast.value())));
            case TO_LONG -> helper(js, RuntimeName.TO_LONG, List.of(argument(cast.value())));
            case TO_FLOAT -> fround(js, cast.value());
            case LOW_32_BITS, LOW_16_BITS, LOW_8_BITS -> lowBits(js, cast);
        }
    }

    private void lowBits(JsWriter js, NumericCast cast) {
        wrapped(js, cast.to(), () -> {
            if (cast.from() == NumericType.FLOAT || cast.from() == NumericType.DOUBLE) {
                helper(js, RuntimeName.TO_INT, List.of(argument(cast.value())));
            } else {
                grouped(js, cast.value());
            }
        });
    }

    private void fround(JsWriter js, Expression value) {
        js.write("Math.fround(");
        value(js, argument(value));
        js.write(")");
    }

    private void arithmeticResult(JsWriter js, ArithmeticResult result) {
        if (result.type() == NumericType.FLOAT) {
            if (result.value() instanceof UnaryExpression step && isStep(step.operator())) {
                js.write(checked(step, floatStep(step.operator(), step.operand().unchecked())));
            } else {
                fround(js, result.value());
            }
            return;
        }
        if (result.value() instanceof UnaryExpression step && isStep(step.operator())) {
            js.write(intStep(step, result.type()));
            return;
        }
        if (argument(result.value()) instanceof BinaryExpression product && product.kind() == BinaryOperator.MULTIPLY) {
            if (result.type() == NumericType.INT) {
                imul(js, product);
            } else {
                wrapped(js, result.type(), () -> imul(js, product));
            }
            return;
        }

        wrapped(js, result.type(), () -> grouped(js, result.value()));
    }

    private void imul(JsWriter js, BinaryExpression product) {
        js.write("Math.imul(");
        value(js, argument(product.left()));
        js.write(", ");
        value(js, argument(product.right()));
        js.write(")");
    }

    private void grouped(JsWriter js, Expression value) {
        var inner = argument(value);
        if (inner instanceof ArithmeticResult result && result.type() == NumericType.INT && isWrappedSum(result)) {
            inner = argument(result.value());
        }

        if (inner instanceof BinaryExpression || inner instanceof ConditionExpression || needsParentheses(inner)) {
            js.write("(");
            value(js, inner);
            js.write(")");
        } else {
            value(js, inner);
        }
    }

    private static void wrapped(JsWriter js, NumericType type, Runnable value) {
        var shift = shift(type);
        if (shift == 0) {
            value.run();
            js.write(" | 0");
            return;
        }

        js.write("(");
        value.run();
        js.write(" << " + shift + ") >> " + shift);
    }

    private static String wrapped(String value, NumericType type) {
        var js = new JsWriter();
        wrapped(js, type, () -> js.write(value));

        return js.text();
    }

    private static int shift(NumericType type) {
        return switch (type) {
            case INT -> 0;
            case SHORT -> 16;
            case BYTE -> 24;
            case LONG, FLOAT, DOUBLE -> throw new IllegalArgumentException("Java does not wrap a " + type.keyword() + " to fewer bits");
        };
    }

    private static Expression argument(Expression value) {
        return value instanceof ParenthesisExpression(Expression expression) ? argument(expression) : value;
    }

    private void standardCall(JsWriter js, StandardCall call) {
        var arguments = call.arguments();
        switch (call.function()) {
            case STRING_LENGTH -> {
                value(js, arguments.getFirst().parenthesized());
                js.write(".length");
            }
            case STRING_IS_EMPTY -> {
                js.write("(");
                value(js, arguments.getFirst().parenthesized());
                js.write(".length === 0)");
            }
            case STRING_CONTAINS -> method(js, "includes", arguments);
            case STRING_STARTS_WITH -> method(js, "startsWith", arguments);
            case STRING_ENDS_WITH -> method(js, "endsWith", arguments);
            case STRING_TO_UPPER_CASE -> method(js, "toUpperCase", arguments);
            case STRING_TO_LOWER_CASE -> method(js, "toLowerCase", arguments);
            case STRING_SUBSTRING_FROM, STRING_SUBSTRING -> helper(js, RuntimeName.SUBSTRING, arguments);
            case STRING_TRIM -> helper(js, RuntimeName.TRIM, arguments);
            case STRING_STRIP -> helper(js, RuntimeName.STRIP, arguments);
            case STRING_IS_BLANK -> helper(js, RuntimeName.IS_BLANK, arguments);
            case STRING_EQUALS_IGNORE_CASE -> helper(js, RuntimeName.EQUALS_IGNORE_CASE, arguments);
            case BYTE_PARSE_BYTE, BYTE_VALUE_OF -> helper(js, RuntimeName.PARSE_BYTE, arguments);
            case SHORT_PARSE_SHORT, SHORT_VALUE_OF -> helper(js, RuntimeName.PARSE_SHORT, arguments);
            case INTEGER_PARSE_INT, INTEGER_VALUE_OF -> helper(js, RuntimeName.PARSE_INT, arguments);
            case LONG_PARSE_LONG, LONG_VALUE_OF -> helper(js, RuntimeName.PARSE_LONG, arguments);
            case FLOAT_PARSE_FLOAT, FLOAT_VALUE_OF -> helper(js, RuntimeName.PARSE_FLOAT, arguments);
            case DOUBLE_PARSE_DOUBLE, DOUBLE_VALUE_OF -> helper(js, RuntimeName.PARSE_DOUBLE, arguments);
            case MATH_ABS_INT -> {
                js.write("(");
                math(js, "abs", arguments);
                js.write(" | 0)");
            }
            case MATH_ROUND_FLOAT -> rounded(js, RuntimeName.TO_INT, arguments);
            case MATH_ROUND_DOUBLE -> rounded(js, RuntimeName.TO_LONG, arguments);
            case MATH_SIGNUM_FLOAT, MATH_SIGNUM_DOUBLE -> math(js, "sign", arguments);
            case MATH_ABS_LONG, MATH_ABS_FLOAT, MATH_ABS_DOUBLE,
                 MATH_MIN_INT, MATH_MIN_LONG, MATH_MIN_FLOAT, MATH_MIN_DOUBLE,
                 MATH_MAX_INT, MATH_MAX_LONG, MATH_MAX_FLOAT, MATH_MAX_DOUBLE,
                 MATH_FLOOR, MATH_CEIL, MATH_SQRT, MATH_EXP, MATH_LOG, MATH_LOG10, MATH_POW ->
                    math(js, call.function().method(), arguments);
            case STRING_EQUALS, INTEGER_EQUALS, LONG_EQUALS, BOOLEAN_EQUALS, ENUM_EQUALS -> {
                js.write("(");
                operand(js, arguments.getFirst().parenthesized());
                js.write(" === ");
                operand(js, arguments.get(1).parenthesized());
                js.write(")");
            }
            case DOUBLE_EQUALS -> {
                js.write("Object.is(");
                value(js, arguments.getFirst());
                js.write(", ");
                value(js, arguments.get(1));
                js.write(")");
            }
            case ENUM_NAME -> value(js, arguments.getFirst().parenthesized());
        }
    }

    private void math(JsWriter js, String name, List<Expression> arguments) {
        js.write("Math." + name);
        arguments(js, arguments);
    }

    private void rounded(JsWriter js, RuntimeName type, List<Expression> arguments) {
        js.write(runtime(type) + "(");
        math(js, "round", arguments);
        js.write(")");
    }

    private void helper(JsWriter js, RuntimeName name, List<Expression> arguments) {
        js.write(runtime(name));
        arguments(js, arguments);
    }

    private void method(JsWriter js, String name, List<Expression> arguments) {
        value(js, arguments.getFirst().parenthesized());
        js.write("." + name + "(");
        for (int i = 1; i < arguments.size(); i++) {
            if (i > 1) js.write(", ");
            value(js, arguments.get(i));
        }
        js.write(")");
    }

    void call(JsWriter js, JsCall call) {
        js.write(imports.function(call.function()));
        arguments(js, call.arguments());
    }

    void call(JsWriter js, WidgetCall call) {
        value(js, call.widget());
        js.write("." + call.method());
        arguments(js, call.arguments());
    }

    private void nonNull(JsWriter js, NonNull check) {
        js.write(runtime(RuntimeName.NON_NULL) + "(");
        switch (argument(check.value())) {
            case JsCall call -> call(js, call);
            case WidgetCall call -> call(js, call);
            case Expression value -> value(js, value);
        }
        js.write(")");
    }

    private void javaDouble(JsWriter js, JavaDouble number) {
        js.write(runtime(RuntimeName.FORMAT_DOUBLE) + "(");
        value(js, number.value());
        js.write(")");
    }

    private void javaFloat(JsWriter js, JavaFloat number) {
        js.write(runtime(RuntimeName.FORMAT_FLOAT) + "(");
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

    private void status(JsWriter js, StatusExpression status) {
        js.write(status(status.owner()) + switch (status) {
            case StatusRead read -> switch (read.facet()) {
                case PENDING -> ".pending()";
                case ERROR -> ".error()";
                case FAILED -> ".failed()";
            };
            case FailedWith failed -> ".failedWith(" + JsWriter.string(failed.exception()) + ")";
            case DetailsOf details -> ".details(" + JsWriter.string(details.exception()) + ")";
            case ClearError ignored -> ".clear()";
        });
    }

    private static String status(StatusOwner owner) {
        return switch (owner.kind()) {
            case HANDLER -> JsNames.status(owner.name());
            case QUERY -> JsNames.query(owner.name()) + ".status";
        };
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

    private String step(UnaryExpression unary) {
        return checked(unary, step(unary.operator(), unary.operand().unchecked()));
    }

    private String intStep(UnaryExpression unary, NumericType type) {
        return checked(unary, intStep(unary.operator(), unary.operand().unchecked(), type));
    }

    private String checked(UnaryExpression unary, String step) {
        return unary.operand() instanceof NonNull check ? "(" + value(check) + ", " + step + ")" : step;
    }

    private String intStep(UnaryOperator operator, Expression operand, NumericType type) {
        var prefix = isPrefix(operator);

        if (isSignal(operand)) {
            var delta = isIncrement(operator) ? "1" : "-1";
            var shift = shift(type) == 0 ? "" : ", " + shift(type);

            return runtime(prefix ? RuntimeName.PRE_INT_STEP : RuntimeName.POST_INT_STEP) + "(" + signal(operand) + ", " + delta + shift + ")";
        }

        if (is(operand, VariableKind.LOCAL)) {
            var name = value(operand);
            var written = "(" + name + " = " + wrapped("(" + name + (isIncrement(operator) ? " + 1" : " - 1") + ")", type) + ")";

            return prefix ? written : wrapped("(" + written + (isIncrement(operator) ? " - 1" : " + 1") + ")", type);
        }

        throw notWritable(operand);
    }

    private String floatStep(UnaryOperator operator, Expression operand) {
        var prefix = isPrefix(operator);

        if (isSignal(operand)) {
            var delta = isIncrement(operator) ? "1" : "-1";

            return runtime(prefix ? RuntimeName.PRE_FLOAT_STEP : RuntimeName.POST_FLOAT_STEP) + "(" + signal(operand) + ", " + delta + ")";
        }

        if (is(operand, VariableKind.LOCAL)) {
            var name = value(operand);
            var written = name + " = Math.fround(" + name + (isIncrement(operator) ? " + 1" : " - 1") + ")";

            return prefix ? "(" + written + ")" : "[" + name + ", " + written + "][0]";
        }

        throw notWritable(operand);
    }

    private String step(UnaryOperator operator, Expression operand) {
        var prefix = isPrefix(operator);

        if (isSignal(operand)) {
            var delta = isIncrement(operator) ? "1" : "-1";

            return runtime(prefix ? RuntimeName.PRE_STEP : RuntimeName.POST_STEP) + "(" + signal(operand) + ", " + delta + ")";
        }

        if (is(operand, VariableKind.LOCAL)) {
            var symbol = operator.symbol();

            return prefix ? symbol + value(operand) : value(operand) + symbol;
        }

        throw notWritable(operand);
    }

    void arguments(JsWriter js, List<Expression> arguments) {
        js.write("(");
        for (int i = 0; i < arguments.size(); i++) {
            if (i > 0) js.write(", ");
            value(js, arguments.get(i));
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

    private static boolean isWrappedSum(ArithmeticResult result) {
        return !isProduct(result.value()) && !(result.value() instanceof UnaryExpression step && isStep(step.operator()));
    }

    private static boolean needsParentheses(Expression value) {
        return switch (value) {
            case ArithmeticResult result when result.type() == NumericType.FLOAT -> false;
            case ArithmeticResult result when result.value() instanceof UnaryExpression step && isStep(step.operator()) ->
                    !isPrefix(step.operator()) && step.operand() instanceof VariableExpression variable && variable.kind() == VariableKind.LOCAL;
            case ArithmeticResult result -> result.type() != NumericType.INT || !isProduct(result.value());
            case JsCall ignored -> true;
            case WidgetCall ignored -> true;
            case NumericCast cast -> switch (CastForm.of(cast)) {
                case VALUE -> needsParentheses(cast.value());
                case TO_INT, TO_LONG, TO_FLOAT -> false;
                case LOW_32_BITS, LOW_16_BITS, LOW_8_BITS -> true;
            };
            default -> false;
        };
    }

    private static boolean isProduct(Expression value) {
        return argument(value) instanceof BinaryExpression binary && binary.kind() == BinaryOperator.MULTIPLY;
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

    private static boolean isPrefix(UnaryOperator operator) {
        return operator == UnaryOperator.PREFIX_INCREMENT || operator == UnaryOperator.PREFIX_DECREMENT;
    }

    private static boolean isIncrement(UnaryOperator operator) {
        return operator == UnaryOperator.PREFIX_INCREMENT || operator == UnaryOperator.POSTFIX_INCREMENT;
    }

    private static IllegalArgumentException notWritable(Expression over) {
        return new IllegalArgumentException("A handler can write only a @State field, a @Bound field, a local variable or a component of a row item, but it writes " + over);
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
