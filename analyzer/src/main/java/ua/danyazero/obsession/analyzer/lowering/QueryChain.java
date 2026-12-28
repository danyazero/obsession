package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.query.QueryStep;

import javax.lang.model.element.ExecutableElement;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

record QueryChain(TreePath of, Map<QueryStep.Kind, TreePath> arguments) {

    static Optional<QueryChain> read(Javac javac, TreePath made) {
        var arguments = new EnumMap<QueryStep.Kind, TreePath>(QueryStep.Kind.class);
        var at = made;
        while (
                at.getLeaf() instanceof MethodInvocationTree call
                && javac.elementOf(at) instanceof ExecutableElement method
                && javac.isQuery(method.getEnclosingElement().asType())
                && method.getAnnotation(QueryStep.class) instanceof QueryStep step
        ) {
            if (arguments.put(step.value(), new TreePath(at, call.getArguments().getFirst())) != null) return Optional.empty();
            if (step.value() == QueryStep.Kind.OF) return Optional.of(new QueryChain(at, arguments));
            if (!(call.getMethodSelect() instanceof MemberSelectTree select)) return Optional.empty();

            at = new TreePath(new TreePath(at, select), select.getExpression());
        }

        return Optional.empty();
    }

    TreePath call() {
        return arguments.get(QueryStep.Kind.OF);
    }

    Optional<TreePath> debounce() {
        return Optional.ofNullable(arguments.get(QueryStep.Kind.DEBOUNCE));
    }

    Optional<TreePath> enabled() {
        return Optional.ofNullable(arguments.get(QueryStep.Kind.ENABLED));
    }
}
