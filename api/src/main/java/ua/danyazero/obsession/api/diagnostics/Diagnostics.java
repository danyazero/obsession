package ua.danyazero.obsession.api.diagnostics;

import com.sun.source.util.TreePath;

import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;

public interface Diagnostics {
    Expression error(TreePath at, ErrorCode code, Object... args);
    Expression warning(TreePath at, ErrorCode code, Object... args);
    boolean hasErrors();
    int errorCount();
}
