package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;

import java.util.Set;

import javax.lang.model.element.VariableElement;

public record Scope(
        Owner owner,
        TreePath path,
        boolean inList,
        Place place,
        Set<VariableElement> dependencies
) {

    public Scope {
        dependencies = Set.copyOf(dependencies);
    }

    public Scope(Owner owner, TreePath path) {
        this(owner, path, false, Place.VALUE, Set.of());
    }

    public Scope at(Tree child) {
        return at(advance(child));
    }

    public Scope at(TreePath path) {
        return new Scope(owner, path, inList, place, dependencies);
    }

    public TreePath advance(Tree child) {
        return new TreePath(path(), child);
    }

    public Scope insideList() {
        return new Scope(owner, path, true, place, dependencies);
    }

    public Scope insideView() {
        return new Scope(owner, path, inList, Place.VIEW, dependencies);
    }

    public Scope insideMethod() {
        return new Scope(owner, path, false, Place.METHOD, Set.of());
    }

    public Scope insideFunction() {
        return new Scope(owner, path, false, Place.FUNCTION, Set.of());
    }

    public Scope insideHandler(Set<VariableElement> dependencies) {
        return new Scope(owner, path, inList, Place.HANDLER, dependencies);
    }

    public boolean inHandler() {
        return place == Place.HANDLER;
    }

    public boolean inMethod() {
        return place == Place.METHOD || place == Place.FUNCTION;
    }

    public boolean isDependency(Object element) {
        return dependencies.contains(element);
    }

}
