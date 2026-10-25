package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

import java.util.Optional;

public class LiteralLowering {
    private final Javac javac;
    private final Diagnostics diagnostics;

    public LiteralLowering(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.diagnostics = diagnostics;
    }

    public Expression lower(Object literal, Scope scope) {
        var literalKind = literalKind(literal);
        if (literalKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_LITERAL_UNSUPPORTED, javac.typeOf(scope));

        return new LiteralExpression(literal, literalKind.get(), javac.positionOf(scope.path()));
    }

    private static Optional<LiteralKind> literalKind(Object literal) {
        return Optional.ofNullable(switch (literal) {
            case null -> LiteralKind.NULL;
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
}
