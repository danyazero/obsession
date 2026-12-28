package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import java.util.Set;
import ua.danyazero.obsession.analyzer.Javac;

import javax.lang.model.element.Element;

final class Uses extends TreePathScanner<Boolean, Void> {

    private final Javac javac;
    private final Set<? extends Element> variables;

    private Uses(Javac javac, Set<? extends Element> variables) {
        this.javac = javac;
        this.variables = variables;
    }

    static boolean any(Javac javac, Set<? extends Element> variables, TreePath tree) {
        var used = new Uses(javac, variables).scan(tree, null);

        return Boolean.TRUE.equals(used);
    }

    @Override
    public Boolean reduce(Boolean first, Boolean second) {
        return Boolean.TRUE.equals(first) || Boolean.TRUE.equals(second);
    }

    @Override
    public Boolean visitIdentifier(IdentifierTree tree, Void unused) {
        return variables.contains(javac.elementOf(getCurrentPath()));
    }

    @Override
    public Boolean visitMemberSelect(MemberSelectTree tree, Void unused) {
        return variables.contains(javac.elementOf(getCurrentPath())) || reduce(false, super.visitMemberSelect(tree, unused));
    }
}
