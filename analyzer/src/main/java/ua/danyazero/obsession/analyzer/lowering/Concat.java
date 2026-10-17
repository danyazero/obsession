package ua.danyazero.obsession.analyzer.lowering;

import java.util.List;

import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

public final class Concat {

    public static final LiteralExpression NULL = new LiteralExpression(null, LiteralKind.NULL, Position.NONE);

    private Concat() {
    }

    public static Expression join(Expression... pieces) {
        return join(List.of(pieces));
    }

    public static Expression join(List<Expression> pieces) {
        if (pieces.isEmpty()) return string("");
        if (pieces.size() == 1) return pieces.getFirst();

        var result = pieces.getFirst().parenthesized();
        for (var piece : pieces.subList(1, pieces.size())) {
            result = append(result, piece);
        }

        return result;
    }
    
    public static String textOf(LiteralExpression literal) {
        return String.valueOf(literal.value());
    }

    public static LiteralExpression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, Position.NONE);
    }

    public static boolean isNull(Expression expression) {
        return expression instanceof LiteralExpression literal 
            && literal.kind() == LiteralKind.NULL;
    }

    private static Expression append(Expression text, Expression piece) {
        if (text instanceof LiteralExpression left && piece instanceof LiteralExpression right) {
            return string(textOf(left) + textOf(right));
        }

        if (text instanceof BinaryExpression chain && chain.right() instanceof LiteralExpression left
            && piece instanceof LiteralExpression right) {
            return new BinaryExpression(chain.left(), BinaryOperator.ADD, string(textOf(left) + textOf(right)), chain.position());
        }

        return new BinaryExpression(text, BinaryOperator.ADD, piece.parenthesized(), text.position());
    }
    
}
