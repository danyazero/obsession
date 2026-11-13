package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;

public record Scope(
        Owner owner,
        TreePath path,
        boolean inList,
        boolean inHandler
) {

    public Scope(Owner owner, TreePath path) {
        this(owner, path, false, false);
    }

    public Scope at(Tree child) {
        return at(advance(child));
    }

    public Scope at(TreePath path) {
        return new Scope(owner, path, inList, inHandler);
    }

    public TreePath advance(Tree child) {
        return new TreePath(path(), child);
    }

    public Scope insideList() {
        return new Scope(owner, path, true, inHandler);
    }

    public Scope insideHandler() {
        return new Scope(owner, path, inList, true);
    }

}
