package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import ua.danyazero.obsession.analyzer.Scope;

@FunctionalInterface
public interface AttributeChainLowerer {
    ElementAttributes lower(LambdaExpressionTree attributes, Scope scope);
}
