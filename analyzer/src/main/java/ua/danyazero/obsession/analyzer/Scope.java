package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;

import java.util.Set;

import javax.lang.model.element.VariableElement;

public record Scope(
        Owner owner,
        TreePath path,
        boolean inList,
        boolean inHandler,
        Set<VariableElement> dependencies
) {

    public Scope {
        dependencies = Set.copyOf(dependencies);
    }

    public Scope(Owner owner, TreePath path) {
        this(owner, path, false, false, Set.of());
    }

    public Scope at(Tree child) {
        return at(advance(child));
    }

    public Scope at(TreePath path) {
        return new Scope(owner, path, inList, inHandler, dependencies);
    }

    public TreePath advance(Tree child) {
        return new TreePath(path(), child);
    }

    public Scope insideList() {
        return new Scope(owner, path, true, inHandler, dependencies);
    }

    public Scope insideHandler(Set<VariableElement> dependencies) {
        return new Scope(owner, path, inList, true, dependencies);
    }

    public boolean isDependency(Object element) {
        return dependencies.contains(element);
    }

}
