package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;

public record Scope(
        Owner owner,
        TreePath path
) {

    public Scope at(Tree child) {
        return at(advance(child));
    }

    public Scope at(TreePath path) {
        return new Scope(owner, path);
    }

    public TreePath advance(Tree child) {
        return new TreePath(path(), child);
    }

}
