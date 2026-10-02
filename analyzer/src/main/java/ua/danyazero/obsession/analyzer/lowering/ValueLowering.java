package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.VariableElement;
import java.util.Optional;

public class ValueLowering implements Lowering<Tree> {
    private final Javac javac;
    private final Diagnostics diagnostics;

    public ValueLowering(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.diagnostics = diagnostics;
    }

    @Override
    public Expression lower(Tree tree, Scope scope) {
        var advancedScope = scope.at(tree);

        return switch (tree) {
            case VariableTree variable -> lowerVariable(variable, advancedScope);
            case LiteralTree literal -> lowerLiteral(literal.getValue(), advancedScope);
            case AssignmentTree assignment -> lowerAssignment(assignment, advancedScope);
            case ConditionalExpressionTree conditional -> lowerConditional(conditional, advancedScope);
            case CompoundAssignmentTree assignment -> lowerCompoundAssignment(assignment, advancedScope);
            case BinaryTree binary -> lowerBinary(binary, advancedScope);
            case UnaryTree unary -> lowerUnary(unary, advancedScope);
            case MemberSelectTree member -> lowerMember(member, advancedScope);
            case IdentifierTree identifier -> lowerIdentifier(identifier, advancedScope);
            default -> diagnostics.error(scope.advance(tree), ErrorCode.VALUE_UNSUPPORTED, tree);
        };
    }

    private Expression lowerMember(MemberSelectTree tree, Scope scope) {
        return switch (javac.elementOf(scope)) {
            case VariableElement element when isConstantField(element) || isThisFieldAccess(tree, element) ->
                    lowerIdentifier(element, scope);
            case null, default -> memberAccess(tree, scope);
        };
    }

    private Expression lowerUnary(UnaryTree tree, Scope scope) {
        var operandScope = scope.at(tree.getExpression());
        var operand = lower(tree.getExpression(), operandScope);

        if (operand.isError())
            return Expression.ERROR;

        return switch (tree.getKind()) {
            case PREFIX_INCREMENT -> mutate(operand, UnaryOperator.PREFIX_INCREMENT, operandScope);
            case PREFIX_DECREMENT -> mutate(operand, UnaryOperator.PREFIX_DECREMENT, operandScope);
            case POSTFIX_INCREMENT -> mutate(operand, UnaryOperator.POSTFIX_INCREMENT, operandScope);
            case POSTFIX_DECREMENT -> mutate(operand, UnaryOperator.POSTFIX_DECREMENT, operandScope);
            case LOGICAL_COMPLEMENT -> new UnaryExpression(UnaryOperator.NOT, operand);
            case UNARY_MINUS -> new UnaryExpression(UnaryOperator.NEGATE, operand);
            case UNARY_PLUS -> operand;
            default -> diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());
        };
    }

    private Expression lowerConditional(ConditionalExpressionTree tree, Scope scope) {
        var condition = lower(tree.getCondition(), scope);
        var whenTrue = lower(tree.getTrueExpression(), scope);
        var whenFalse = lower(tree.getFalseExpression(), scope);

        if (condition.isError() || whenTrue.isError() || whenFalse.isError()) return Expression.ERROR;

        return new ConditionExpression(condition, whenTrue, whenFalse);
    }

    private Expression lowerCompoundAssignment(CompoundAssignmentTree tree, Scope scope) {
        var target = lowerAssignmentTarget(tree.getVariable(), scope);
        if (target.isError()) return target;

        var operatorKind = compoundOperatorKind(tree);
        if (operatorKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());

        var left = new Operand(target, scope.at(tree.getVariable()));
        var right = lowerOperand(tree.getExpression(), scope);

        var operation = combine(left, operatorKind.get(), right.parenthesized(), scope);
        if (operation.isError()) return operation;

        return new AssignmentExpression(target, operation);
    }

    private Expression lowerAssignment(AssignmentTree tree, Scope scope) {
        var target = lowerAssignmentTarget(tree.getVariable(), scope);
        if (target.isError()) return target;

        var value = lower(tree.getExpression(), scope);
        if (value.isError()) return value;

        return new AssignmentExpression(target, value);
    }

    private Expression lowerVariable(VariableTree tree, Scope scope) {
        return javac.elementOf(scope) instanceof VariableElement variableElement
                ? new VariableExpression(tree.getName().toString(), variableKind(variableElement))
                : new VariableExpression(tree.getName().toString(), VariableKind.DEFAULT);
    }

    private Expression lowerIdentifier(IdentifierTree tree, Scope scope) {
        if (!(javac.elementOf(scope) instanceof VariableElement variable))
            return new VariableExpression(tree.getName().toString(), VariableKind.DEFAULT);

        return lowerIdentifier(variable, scope);
    }

    private Expression lowerIdentifier(VariableElement variable, Scope scope) {
        if (isConstantField(variable)) return lowerLiteral(variable.getConstantValue(), scope);
        if (isStaticField(variable))
            return diagnostics.error(scope.path(), ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT, variable.getSimpleName());

        var variableKind = variableKind(variable);
        if (isPropRead(variableKind)) scope.read(variable.getSimpleName().toString());

        return new VariableExpression(variable.getSimpleName().toString(), variableKind);
    }

    private Expression lowerLiteral(Object value, Scope scope) {
        var literalKind = literalKind(value);
        if (literalKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_LITERAL_UNSUPPORTED, javac.typeOf(scope));

        return new LiteralExpression(value, literalKind.get());
    }

    private Expression lowerBinary(BinaryTree tree, Scope scope) {
        var left = lowerOperand(tree.getLeftOperand(), scope);
        var right = lowerOperand(tree.getRightOperand(), scope);
        var operatorKind = operatorKind(tree.getKind());

        if (operatorKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());

        return combine(left, operatorKind.get(), right, scope);
    }

    private Operand lowerOperand(Tree tree, Scope scope) {
        var operandScope = scope.at(tree);

        return new Operand(lower(tree, operandScope), operandScope);
    }

    private Expression combine(Operand left, BinaryOperator kind, Operand right, Scope scope) {
        if (left.expression().isError() || right.expression().isError())
            return Expression.ERROR;

        var type = javac.typeOf(scope);

        if (kind == BinaryOperator.DIVIDE && javac.isIntegral(type)) {
            return new TruncatingDivide(left.expression(), right.expression());
        }

        if (kind == BinaryOperator.ADD && javac.isString(type)) {
            return new BinaryExpression(asText(left), BinaryOperator.ADD, asText(right));
        }

        return new BinaryExpression(left.expression(), kind, right.expression());
    }


    private VariableKind variableKind(VariableElement variable) {
        if (variable.getKind() == ElementKind.LOCAL_VARIABLE) return VariableKind.LOCAL;
        if (variable.getAnnotation(State.class) != null) return VariableKind.STATE;
        if (isPlainField(variable)) return VariableKind.FIELD;

        return VariableKind.DEFAULT;
    }

    private Expression lowerAssignmentTarget(Tree variable, Scope scope) {
        var variableScope = scope.at(variable);
        var lowered = lower(variable, variableScope);

        return requireAssignable(lowered, variableScope).orElse(lowered);
    }

    private Expression asText(Operand operand) {
        return javac.isFloating(javac.typeOf(operand.scope())) ? new JavaDouble(operand.expression()) : operand.expression();
    }

    private Optional<Expression> requireAssignable(Expression expression, Scope scope) {
        if (expression instanceof VariableExpression variable && isProp(variable))
            return Optional.of(diagnostics.error(scope.path(), ErrorCode.VALUE_PROP_ASSIGNED, javac.nameOf(scope)));

        return Optional.empty();
    }

    private Expression mutate(Expression operand, UnaryOperator operator, Scope scope) {
        return requireAssignable(operand, scope).orElseGet(() -> new UnaryExpression(operator, operand));
    }

    private Expression memberAccess(MemberSelectTree tree, Scope scope) {
        var target = lower(tree.getExpression(), scope);
        if (target.isError()) return Expression.ERROR;

        return new MemberExpression(tree.getIdentifier().toString(), target);
    }

    private static Optional<LiteralKind> literalKind(Object literal) {
        return Optional.ofNullable(switch (literal) {
            case String ignored -> LiteralKind.STRING;
            case Boolean ignored -> LiteralKind.BOOLEAN;
            case Integer ignored -> LiteralKind.INT;
            case Short ignored -> LiteralKind.INT;
            case Byte ignored -> LiteralKind.INT;
            case Long ignored -> LiteralKind.LONG;
            case Double ignored -> LiteralKind.DOUBLE;
            case Float ignored -> LiteralKind.DOUBLE;
            default -> null;
        });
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
            default -> null;
        });
    }

    private static boolean isProp(VariableExpression variable) {
        return variable.kind() == VariableKind.PROP || variable.kind() == VariableKind.REACTIVE_PROP;
    }

    private static boolean isPropRead(VariableKind kind) {
        return kind == VariableKind.PROP || kind == VariableKind.REACTIVE_PROP;
    }

    private static boolean isConstantField(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD && variable.getConstantValue() != null;
    }

    private static boolean isThisFieldAccess(MemberSelectTree node, VariableElement field) {
        return isThis(node.getExpression()) && field.getKind() == ElementKind.FIELD;
    }

    private static boolean isThis(Tree tree) {
        return tree instanceof IdentifierTree identifier && identifier.getName().contentEquals("this");
    }

    private static boolean isStaticField(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD && isStatic(variable);
    }

    private static boolean isStatic(Element element) {
        return element.getModifiers().contains(Modifier.STATIC);
    }

    private static boolean isPlainField(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD && !variable.getSimpleName().contentEquals("this");
    }

}
