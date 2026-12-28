package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.blueprint.QueryStepKind;

import javax.lang.model.element.ExecutableElement;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

record QueryChain(TreePath of, Map<QueryStepKind, TreePath> arguments) {

    static Optional<QueryChain> read(Javac javac, TreePath made) {
        var arguments = new EnumMap<QueryStepKind, TreePath>(QueryStepKind.class);
        var at = made;
        var step = stepOf(javac, at);
        while (step.isPresent() && at.getLeaf() instanceof MethodInvocationTree call) {
            if (arguments.put(step.get(), new TreePath(at, call.getArguments().getFirst())) != null) return Optional.empty();
            if (step.get() == QueryStepKind.OF) return Optional.of(new QueryChain(at, arguments));
            if (!(call.getMethodSelect() instanceof MemberSelectTree select)) return Optional.empty();

            at = new TreePath(new TreePath(at, select), select.getExpression());
            step = stepOf(javac, at);
        }

        return Optional.empty();
    }

    TreePath call() {
        return arguments.get(QueryStepKind.OF);
    }

    Optional<TreePath> debounce() {
        return Optional.ofNullable(arguments.get(QueryStepKind.DEBOUNCE));
    }

    Optional<TreePath> enabled() {
        return Optional.ofNullable(arguments.get(QueryStepKind.ENABLED));
    }

    private static Optional<QueryStepKind> stepOf(Javac javac, TreePath call) {
        return javac.elementOf(call) instanceof ExecutableElement method ? Marker.QUERY_STEP.of(method) : Optional.empty();
    }
}
