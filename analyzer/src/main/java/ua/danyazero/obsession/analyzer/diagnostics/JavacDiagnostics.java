package ua.danyazero.obsession.analyzer.diagnostics;

import com.sun.source.util.TreePath;
import com.sun.source.util.Trees;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;

import javax.tools.Diagnostic;
import java.util.HashSet;
import java.util.Set;

public class JavacDiagnostics implements Diagnostics {
    private final Trees trees;
    private final Set<String> reported = new HashSet<>();
    private boolean failed;

    public JavacDiagnostics(Trees trees) {
        this.trees = trees;
    }

    @Override
    public Expression error(TreePath at, ErrorCode code, Object... args) {
        report(Diagnostic.Kind.ERROR, at, code, args);
        failed = true;

        return Expression.ERROR;
    }

    @Override
    public Expression warning(TreePath at, ErrorCode code, Object... args) {
        report(Diagnostic.Kind.WARNING, at, code, args);

        return Expression.ERROR;
    }

    @Override
    public boolean hasErrors() {
        return failed;
    }

    private void report(Diagnostic.Kind kind, TreePath at, ErrorCode code, Object... args) {
        if (!reported.add(key(at, code))) return;

        trees.printMessage(kind, code.format(args), at.getLeaf(), at.getCompilationUnit());
    }

    private static String key(TreePath at, ErrorCode code) {
        return code.id() + "@" + System.identityHashCode(at.getLeaf());
    }
}
