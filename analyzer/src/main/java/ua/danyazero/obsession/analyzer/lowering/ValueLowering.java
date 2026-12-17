package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.list.EditStep;
import ua.danyazero.obsession.api.list.ListAddition;
import ua.danyazero.obsession.api.list.ListReads;
import ua.danyazero.obsession.api.list.ListStep;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.*;
import javax.lang.model.type.TypeKind;
import java.util.ArrayList;
import java.util.Optional;

import static ua.danyazero.obsession.analyzer.lowering.VariableLowering.isInlinedConstant;

public class ValueLowering {
    private static final String ERROR_DETAILS = "ua.danyazero.obsession.api.action.ErrorDetails";

    private final Javac javac;
    private final RefLowering refs;
    private final ListLowering lists;
    private final HelperLowering helpers;
    private final VariableLowering variables;
    private final LiteralLowering literals;
    private final Diagnostics diagnostics;

    public ValueLowering(Javac javac, VariableLowering variables, LiteralLowering literals, Diagnostics diagnostics) {
        this.javac = javac;
        this.variables = variables;
        this.literals = literals;
        this.diagnostics = diagnostics;
        this.lists = new ListLowering(javac, this, diagnostics);
        this.refs = new RefLowering(javac, this, variables, diagnostics);
        this.helpers = new HelperLowering(javac, this, diagnostics);
    }

    public Expression lower(Tree tree, Scope scope) {
        var advancedScope = scope.at(tree);

        return switch (tree) {
            case VariableTree variable -> variables.lower(variable, advancedScope);
            case LiteralTree literal -> literals.lower(literal.getValue(), advancedScope);
            case AssignmentTree assignment -> lowerAssignment(assignment, advancedScope);
            case ConditionalExpressionTree conditional -> lowerConditional(conditional, advancedScope);
            case CompoundAssignmentTree assignment -> lowerCompoundAssignment(assignment, advancedScope);
            case BinaryTree binary -> lowerBinary(binary, advancedScope);
            case UnaryTree unary -> lowerUnary(unary, advancedScope);
            case MemberSelectTree member -> lowerMember(member, advancedScope);
            case IdentifierTree identifier -> lowerIdentifier(identifier, advancedScope);
            case MethodInvocationTree invocation -> lowerInvocation(invocation, advancedScope);
            case ParenthesizedTree parenthesized -> lowerParenthesized(parenthesized, advancedScope);
            case NewClassTree created -> lowerRecord(created, advancedScope);
            default -> diagnostics.error(scope.advance(tree), ErrorCode.VALUE_UNSUPPORTED, tree);
        };
    }

    boolean isHelperCall(MethodInvocationTree invocation, Scope scope) {
        return helpers.isHelperCall(invocation, scope);
    }

    private Expression lowerRecord(NewClassTree tree, Scope scope) {
        if (
                tree.getClassBody() != null
                || !(javac.elementOf(scope) instanceof ExecutableElement constructor)
                || !javac.isCanonicalConstructor(constructor)
        ) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_NEW_UNSUPPORTED, tree);
        }

        var fields = new ArrayList<FieldValue>();
        for (int i = 0; i < tree.getArguments().size(); i++) {
            var value = lower(tree.getArguments().get(i), scope);
            if (value.isError()) return Expression.ERROR;

            fields.add(new FieldValue(constructor.getParameters().get(i).getSimpleName().toString(), value));
        }

        return new RecordValue(
                javac.printedName(javac.typeOf(scope)),
                fields,
                javac.positionOf(scope.path())
        );
    }

    public Expression lowerRef(Tree tree, Scope scope) {
        return refs.ref(tree, scope);
    }

    private Expression lowerIdentifier(IdentifierTree identifier, Scope scope) {
        if (isCatchParameter(scope)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_CATCH_PARAMETER_USE, identifier.getName().toString());
        }

        return refs.isRef(scope)
                ? diagnostics.error(scope.path(), ErrorCode.VALUE_REF_BARE, javac.nameOf(scope))
                : variables.lower(identifier, scope);
    }

    private Expression lowerInvocation(MethodInvocationTree invocation, Scope scope) {
        if (javac.elementOf(scope) instanceof ExecutableElement method && javac.isListOf(method)) {
            return listOf(invocation, scope);
        }

        if (helpers.isHelperCall(invocation, scope)) {
            return helpers.lower(invocation, scope);
        }

        if (
                invocation.getMethodSelect() instanceof MemberSelectTree select
                && javac.elementOf(scope) instanceof ExecutableElement method
        ) {
            var receiver = scope.at(select).at(select.getExpression());
            if (isCatchParameter(receiver)) return readCatchParameter(select, receiver, scope);
            if (scope.isDependency(javac.elementOf(receiver))) {
                return diagnostics.error(receiver.path(), ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED, select.getExpression().toString());
            }

            var listStep = method.getAnnotation(ListStep.class);
            if (listStep != null) return lists.step(invocation, select, listStep, scope);

            var listReads = method.getAnnotation(ListReads.class);
            if (listReads != null) return lists.read(invocation, select, listReads, scope);

            if (method.getAnnotation(ListAddition.class) != null) return lists.add(invocation, select, scope);

            var editStep = method.getAnnotation(EditStep.class);
            if (editStep != null) return refs.edit(invocation, select, editStep, scope);

            if (javac.isRefMethod(method)) return refs.invocation(invocation, select, method, scope);
            if (javac.isRecordAccessor(method)) return memberAccess(select, scope);
            if (isCallbackMethod(method)) return callbackCall(invocation, select, scope);
        }

        return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
    }

    private Expression readCatchParameter(MemberSelectTree select, Scope receiver, Scope scope) {
        var member = switch (select.getIdentifier().toString()) {
            case "getMessage" -> "message";
            case "details" -> javac.isAssignable(javac.typeOf(receiver), ERROR_DETAILS) ? "details" : null;
            default -> null;
        };
        if (member == null) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_CATCH_PARAMETER_USE, javac.nameOf(receiver).toString());
        }

        var parameter = variables.lower(select.getExpression(), receiver);
        return new MemberExpression(member, parameter, javac.positionOf(scope.path()));
    }

    private Expression listOf(MethodInvocationTree invocation, Scope scope) {
        var items = new ArrayList<Expression>();
        for (var argument : invocation.getArguments()) {
            var item = lower(argument, scope);
            if (item.isError()) return Expression.ERROR;

            items.add(item);
        }

        return new ListValue(items, javac.positionOf(scope.path()));
    }

    private Expression callbackCall(MethodInvocationTree invocation, MemberSelectTree select, Scope scope) {
        var callback = lower(select.getExpression(), scope.at(select));
        if (callback.isError()) return Expression.ERROR;
        if (!(callback instanceof VariableExpression variable && variable.kind() == VariableKind.PROP)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
        }

        if (!scope.inHandler()) {
            return  diagnostics.error(scope.path(), ErrorCode.VALUE_CALLBACK_CALL_OUTSIDE_HANDLER, invocation);
        }

        var arguments = new ArrayList<Expression>();
        for (var argument : invocation.getArguments()) {
            var value = lower(argument, scope);
            if (value.isError()) return Expression.ERROR;

            arguments.add(value);
        }

        return new CallbackCall(callback, arguments, javac.positionOf(scope.path()));
    }

    private Expression lowerParenthesized(ParenthesizedTree parenthesized, Scope scope) {
        var expression = lower(parenthesized.getExpression(), scope.at(parenthesized.getExpression()));
        if (expression.isError()) return Expression.ERROR;

        return new ParenthesisExpression(expression);
    }

    private Expression lowerMember(MemberSelectTree tree, Scope scope) {
        if (refs.isRef(scope)) return diagnostics.error(scope.path(), ErrorCode.VALUE_REF_BARE, javac.nameOf(scope));

        return switch (javac.elementOf(scope)) {
            case VariableElement element when isInlinedConstant(element) 
                        || isThisFieldAccess(tree, element) 
                        || isTypeQualified(tree, scope) ->
                    variables.lowerVariable(element, scope);
            case null, default -> memberAccess(tree, scope);
        };
    }

    private Expression lowerUnary(UnaryTree tree, Scope scope) {
        var operandScope = scope.at(tree.getExpression());
        var operand = lower(tree.getExpression(), operandScope);

        if (operand.isError())
            return Expression.ERROR;

        return switch (tree.getKind()) {
            case PREFIX_INCREMENT -> mutate(operand, UnaryOperator.PREFIX_INCREMENT, operandScope, scope);
            case PREFIX_DECREMENT -> mutate(operand, UnaryOperator.PREFIX_DECREMENT, operandScope, scope);
            case POSTFIX_INCREMENT -> mutate(operand, UnaryOperator.POSTFIX_INCREMENT, operandScope, scope);
            case POSTFIX_DECREMENT -> mutate(operand, UnaryOperator.POSTFIX_DECREMENT, operandScope, scope);
            case LOGICAL_COMPLEMENT -> new UnaryExpression(UnaryOperator.NOT, operand, javac.positionOf(scope.path()));
            case UNARY_MINUS -> new UnaryExpression(UnaryOperator.NEGATE, operand, javac.positionOf(scope.path()));
            case UNARY_PLUS -> operand;
            default -> diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());
        };
    }

    private Expression lowerConditional(ConditionalExpressionTree tree, Scope scope) {
        var condition = lower(tree.getCondition(), scope);
        var whenTrue = lower(tree.getTrueExpression(), scope);
        var whenFalse = lower(tree.getFalseExpression(), scope);

        if (condition.isError() || whenTrue.isError() || whenFalse.isError()) return Expression.ERROR;

        return new ConditionExpression(condition, whenTrue, whenFalse, javac.positionOf(scope.path()));
    }

    private Expression lowerCompoundAssignment(CompoundAssignmentTree tree, Scope scope) {
        var target = lowerAssignmentTarget(tree.getVariable(), scope);
        if (target.isError()) return target;

        var operatorKind = compoundOperatorKind(tree);
        if (operatorKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());

        var isText = isTextConcat(operatorKind.get(), scope);
        var right = isText ? lowerText(tree.getExpression(), scope) : lower(tree.getExpression(), scope);

        var operation = combine(target, operatorKind.get(), right.parenthesized(), scope);
        if (operation.isError()) return operation;

        return new AssignmentExpression(target, operation, javac.positionOf(scope.path()));
    }

    private Expression lowerAssignment(AssignmentTree tree, Scope scope) {
        var target = lowerAssignmentTarget(tree.getVariable(), scope);
        if (target.isError()) return target;

        var value = lower(tree.getExpression(), scope);
        if (value.isError()) return value;

        return new AssignmentExpression(target, value, javac.positionOf(scope.path()));
    }

    private Expression lowerBinary(BinaryTree tree, Scope scope) {
        var operatorKind = operatorKind(tree.getKind());

        if (operatorKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());

        var isText = isTextConcat(operatorKind.get(), scope);
        var left = isText ? lowerText(tree.getLeftOperand(), scope) : lower(tree.getLeftOperand(), scope);
        var right = isText ? lowerText(tree.getRightOperand(), scope) : lower(tree.getRightOperand(), scope);

        return combine(left, operatorKind.get(), right, scope);
    }

    public Expression lowerText(Tree tree, Scope scope) {
        var operandScope = scope.at(tree);
        var expression = lower(tree, operandScope);
        if (expression.isError()) return Expression.ERROR;

        return javac.isFloating(javac.typeOf(operandScope)) ? new JavaDouble(expression) : expression;
    }

    private Expression combine(Expression left, BinaryOperator kind, Expression right, Scope scope) {
        if (left.isError() || right.isError())
            return Expression.ERROR;

        if (isTextConcat(kind, scope)) {
            return Concat.join(left, right);
        }

        if (kind == BinaryOperator.DIVIDE && javac.isIntegral(javac.typeOf(scope))) {
            return new TruncatingDivide(left, right, javac.positionOf(scope.path()));
        }

        return new BinaryExpression(left, kind, right, javac.positionOf(scope.path()));
    }

    private Expression lowerAssignmentTarget(Tree variable, Scope scope) {
        var variableScope = scope.at(variable);
        var lowered = lower(variable, variableScope);

        return requireAssignable(lowered, variableScope).orElse(lowered);
    }
    
    private Expression mutate(Expression operand, UnaryOperator operator, Scope operandScope, Scope unaryScope) {
        return requireAssignable(operand, operandScope)
            .orElseGet(() -> new UnaryExpression(operator, operand, javac.positionOf(unaryScope.path())));
    }

    private Optional<Expression> requireAssignable(Expression expression, Scope scope) {
        if (expression instanceof VariableExpression variable && isProp(variable))
            return Optional.of(diagnostics.error(scope.path(), ErrorCode.VALUE_PROP_ASSIGNED, javac.nameOf(scope)));

        return Optional.empty();
    }

    private Expression memberAccess(MemberSelectTree tree, Scope scope) {
        var target = lower(tree.getExpression(), scope);
        if (target.isError()) return Expression.ERROR;

        return new MemberExpression(tree.getIdentifier().toString(), target, javac.positionOf(scope.path()));
    }

    private static Optional<BinaryOperator> compoundOperatorKind(CompoundAssignmentTree node) {
        return Optional.ofNullable(switch (node.getKind()) {
            case PLUS_ASSIGNMENT -> BinaryOperator.ADD;
            case MINUS_ASSIGNMENT -> BinaryOperator.SUBTRACT;
            case DIVIDE_ASSIGNMENT -> BinaryOperator.DIVIDE;
            case MULTIPLY_ASSIGNMENT -> BinaryOperator.MULTIPLY;
            default -> null;
        });
    }

    private static Optional<BinaryOperator> operatorKind(Tree.Kind kind) {
        return Optional.ofNullable(switch (kind) {
            case PLUS -> BinaryOperator.ADD;
            case MINUS -> BinaryOperator.SUBTRACT;
            case DIVIDE -> BinaryOperator.DIVIDE;
            case MULTIPLY -> BinaryOperator.MULTIPLY;
            case CONDITIONAL_OR -> BinaryOperator.OR;
            case CONDITIONAL_AND -> BinaryOperator.AND;
            case EQUAL_TO -> BinaryOperator.EQUAL;
            case NOT_EQUAL_TO -> BinaryOperator.NOT_EQUAL;
            case LESS_THAN -> BinaryOperator.LESS;
            case GREATER_THAN -> BinaryOperator.GREATER;
            case GREATER_THAN_EQUAL -> BinaryOperator.GREATER_EQUAL;
            case LESS_THAN_EQUAL -> BinaryOperator.LESS_EQUAL;
            default -> null;
        });
    }

    private boolean isCatchParameter(Scope scope) {
        return javac.elementOf(scope) instanceof VariableElement variable
               && variable.getKind() == ElementKind.EXCEPTION_PARAMETER;
    }

    private boolean isCallbackMethod(ExecutableElement method) {
        return method.getModifiers().contains(Modifier.ABSTRACT)
                && method.getReturnType().getKind() == TypeKind.VOID;
    }

    private boolean isTextConcat(BinaryOperator kind, Scope scope) {
        return kind == BinaryOperator.ADD && javac.isString(javac.typeOf(scope));
    }

    private boolean isTypeQualified(MemberSelectTree tree, Scope scope) {
        return javac.elementOf(scope.advance(tree.getExpression())) instanceof TypeElement;
    }

    private static boolean isProp(VariableExpression variable) {
        return variable.kind() == VariableKind.PROP || variable.kind() == VariableKind.REACTIVE_PROP;
    }

    private static boolean isThisFieldAccess(MemberSelectTree node, VariableElement field) {
        return Javac.isThis(node.getExpression()) && field.getKind() == ElementKind.FIELD;
    }

}
