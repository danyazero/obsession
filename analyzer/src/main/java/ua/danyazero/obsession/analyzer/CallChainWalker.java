package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;

public abstract class CallChainWalker {
    protected final Tree tree;
    protected final Scope scope;

    public CallChainWalker(Tree tree, Scope scope) {
        this.tree = tree;
        this.scope = scope;
    }

    public void walk() {
        collect(tree, scope);
    }

    private void collect(Tree body, Scope scope) {
        if (!(body instanceof MethodInvocationTree invocation)) return;

        var invocationScope = scope.at(invocation);

        if (invocation.getMethodSelect() instanceof MemberSelectTree member) {
            collect(member.getExpression(), invocationScope.at(member));
        }

        next(invocation, invocationScope);
    }

    protected abstract void next(MethodInvocationTree tree, Scope scope);
}