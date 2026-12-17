package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.IdentifierTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Javac;

import javax.lang.model.element.Element;

final class LocalUses extends TreePathScanner<Boolean, Void> {

    private final Javac javac;
    private final Element variable;

    private LocalUses(Javac javac, Element variable) {
        this.javac = javac;
        this.variable = variable;
    }

    static boolean isUsed(Javac javac, TreePath declaration) {
        var used = new LocalUses(javac, javac.elementOf(declaration)).scan(declaration.getParentPath(), null);

        return Boolean.TRUE.equals(used);
    }

    @Override
    public Boolean reduce(Boolean first, Boolean second) {
        return Boolean.TRUE.equals(first) || Boolean.TRUE.equals(second);
    }

    @Override
    public Boolean visitIdentifier(IdentifierTree tree, Void unused) {
        return variable.equals(javac.elementOf(getCurrentPath()));
    }
}
