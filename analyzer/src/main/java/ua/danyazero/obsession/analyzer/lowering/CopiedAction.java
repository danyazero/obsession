package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.util.TreePath;

import java.util.Map;

import ua.danyazero.obsession.blueprint.action.Action;

record CopiedAction(Action action, Map<String, TreePath> reads) {

    CopiedAction {
        reads = Map.copyOf(reads);
    }
}
