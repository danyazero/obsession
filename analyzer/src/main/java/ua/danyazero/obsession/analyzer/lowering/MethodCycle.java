package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Javac;

import javax.lang.model.element.ExecutableElement;
import java.util.HashSet;
import java.util.Set;

final class MethodCycle extends TreePathScanner<Boolean, Set<ExecutableElement>> {

    private final Javac javac;
    private final ExecutableElement method;

    private MethodCycle(Javac javac, ExecutableElement method) {
        this.javac = javac;
        this.method = method;
    }

    static boolean has(Javac javac, ExecutableElement method) {
        return isCalledFrom(method, method, javac, new HashSet<>());
    }

    @Override
    public Boolean reduce(Boolean first, Boolean second) {
        return Boolean.TRUE.equals(first) || Boolean.TRUE.equals(second);
    }

    @Override
    public Boolean visitMethodInvocation(MethodInvocationTree tree, Set<ExecutableElement> visited) {
        return leadsToTheMethod(visited) || reduce(false, super.visitMethodInvocation(tree, visited));
    }

    @Override
    public Boolean visitMemberReference(MemberReferenceTree tree, Set<ExecutableElement> visited) {
        return !StatusLowering.isStatusArgument(javac, getCurrentPath())
               && (leadsToTheMethod(visited) || reduce(false, super.visitMemberReference(tree, visited)));
    }

    private boolean leadsToTheMethod(Set<ExecutableElement> visited) {
        return javac.elementOf(getCurrentPath()) instanceof ExecutableElement called
               && called.getEnclosingElement().equals(method.getEnclosingElement())
               && (called.equals(method) || visited.add(called) && isCalledFrom(called, method, javac, visited));
    }

    private static boolean isCalledFrom(ExecutableElement caller, ExecutableElement method, Javac javac, Set<ExecutableElement> visited) {
        var declaration = javac.pathOf(caller);

        return declaration != null
               && declaration.getLeaf() instanceof MethodTree
               && Boolean.TRUE.equals(new MethodCycle(javac, method).scan(declaration, visited));
    }
}
