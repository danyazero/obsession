package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.Tree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.*;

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
            case LiteralTree literal -> literal(literal, advancedScope);
            case BinaryTree binary -> binary(binary, advancedScope);
            default -> diagnostics.error(scope.advance(tree), ErrorCode.VALUE_UNSUPPORTED, tree);
        };
    }

    private Expression literal(LiteralTree tree, Scope scope) {
        return switch (tree.getValue()) {
            case null -> new LiteralExpression(null, LiteralKind.NULL);
            case String text -> new LiteralExpression(text, LiteralKind.STRING);
            case Boolean flag -> new LiteralExpression(flag, LiteralKind.BOOLEAN);
            case Integer number -> new LiteralExpression(number, LiteralKind.INT);
            case Short number -> new LiteralExpression(number.intValue(), LiteralKind.INT);
            case Byte number -> new LiteralExpression(number.intValue(), LiteralKind.INT);
            case Long number -> new LiteralExpression(number, LiteralKind.LONG);
            case Double number -> new LiteralExpression(number, LiteralKind.DOUBLE);
            case Float number -> new LiteralExpression(number.doubleValue(), LiteralKind.DOUBLE);
            default -> diagnostics.error(scope.path(), ErrorCode.VALUE_LITERAL_UNSUPPORTED, javac.typeOf(scope));
        };
    }

    private Expression binary(BinaryTree tree, Scope scope) {
        var leftScope = scope.at(tree.getLeftOperand());
        var rightScope = scope.at(tree.getRightOperand());

        var left = lower(tree.getLeftOperand(), leftScope);
        var right = lower(tree.getRightOperand(), rightScope);
        var operator = operatorOf(tree.getKind());

        if (operator.isEmpty()) return diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());
        if (left.isError() || right.isError()) return Expression.ERROR;
        var type = javac.typeOf(scope);

        if (operator.get() == BinaryOperator.DIVIDE && javac.isIntegral(type)) {
            return new TruncatingDivide(left, right);
        }

        if (operator.get() == BinaryOperator.ADD && javac.isString(type)) {
            return new BinaryExpression(asText(left, leftScope), BinaryOperator.ADD, asText(right, rightScope));
        }

        return new BinaryExpression(left, operator.get(), right);
    }

    private Expression asText(Expression operand, Scope operandScope) {
        return javac.isFloating(javac.typeOf(operandScope)) ? new JavaDouble(operand) : operand;
    }

    private static Optional<BinaryOperator> operatorOf(Tree.Kind kind) {
        return Optional.ofNullable(switch (kind) {
            case PLUS -> BinaryOperator.ADD;
            case MINUS -> BinaryOperator.SUBTRACT;
            case DIVIDE -> BinaryOperator.DIVIDE;
            case MULTIPLY -> BinaryOperator.MULTIPLY;
            default -> null;
        });
    }

}
