package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.Tree;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.Expression;

public class ValueLowering implements Lowering<Tree> {
    private final Diagnostics diagnostics;

    public ValueLowering(Diagnostics diagnostics) {
        this.diagnostics = diagnostics;
    }

    @Override
    public Expression lower(Tree tree, Scope scope) {
        return switch (tree) {
            default -> diagnostics.error(scope.advance(tree), ErrorCode.VALUE_UNSUPPORTED, tree);
        };
    }

}
