package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Javac;

import javax.lang.model.element.*;
import java.util.ArrayList;
import java.util.List;

public class FieldReads extends TreePathScanner<Void, List<TreePath>> {

    private final Javac javac;
    private final TypeElement owner;

    private FieldReads(Javac javac, TypeElement owner) {
        this.javac = javac;
        this.owner = owner;
    }

    static List<TreePath> of(Javac javac, TypeElement owner, TreePath tree) {
        var reads = new ArrayList<TreePath>();
        new FieldReads(javac, owner).scan(tree, reads);

        return reads;
    }

    @Override
    public Void visitMemberSelect(MemberSelectTree tree, List<TreePath> reads) {
        add(reads);

        return super.visitMemberSelect(tree, reads);
    }

    @Override
    public Void visitIdentifier(IdentifierTree tree, List<TreePath> reads) {
        if (!Javac.isThis(tree)) add(reads);

        return null;
    }

    private void add(List<TreePath> reads) {
        if (isFieldOfOwner(javac.elementOf(getCurrentPath()))) {
            reads.add(getCurrentPath());
        }
    }

    private boolean isFieldOfOwner(Element element) {
        return element instanceof VariableElement variable
                && variable.getKind() == ElementKind.FIELD
                && !variable.getModifiers().contains(Modifier.STATIC)
                && owner.equals(variable.getEnclosingElement());
    }
}
