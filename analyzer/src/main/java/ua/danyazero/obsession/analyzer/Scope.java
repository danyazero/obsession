package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;

public record Scope(
        Unit unit,
        TreePath path
) {

    public TreePath advance(Tree child) {
        return new TreePath(path(), child);
    }

}
