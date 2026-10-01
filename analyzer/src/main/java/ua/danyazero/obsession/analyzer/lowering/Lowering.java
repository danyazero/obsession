package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.Tree;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.blueprint.expression.Expression;

@FunctionalInterface
public interface Lowering<T extends Tree> {
    Expression lower(T tree, Scope scope);
}
