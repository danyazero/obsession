package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Javac;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import java.util.HashMap;
import java.util.Map;

final class HandlerUses extends TreePathScanner<Void, Void> {
    private static final String HANDLER = "ua.danyazero.obsession.api.action.Handler";

    private final Javac javac;
    private final Map<String, Boolean> handlers = new HashMap<>();

    private HandlerUses(Javac javac) {
        this.javac = javac;
    }

    static Map<String, Boolean> of(Javac javac, TypeElement component) {
        var uses = new HandlerUses(javac);
        uses.scan(javac.pathOf(component), null);

        return Map.copyOf(uses.handlers);
    }

    @Override
    public Void visitMemberReference(MemberReferenceTree tree, Void ignored) {
        var path = getCurrentPath();
        if (
                Javac.isThis(tree.getQualifierExpression())
                && javac.elementOf(path) instanceof ExecutableElement method
                && !isStatusArgument(path)
        ) {
            var type = javac.expressionTypeOf(path);
            if (javac.isAssignable(type, HANDLER)) {
                handlers.merge(method.getSimpleName().toString(), hasRun(method, type), Boolean::logicalOr);
            }
        }

        return super.visitMemberReference(tree, ignored);
    }

    private boolean isStatusArgument(TreePath path) {
        var parent = path.getParentPath();

        return parent.getLeaf() instanceof MethodInvocationTree
               && javac.elementOf(parent) instanceof ExecutableElement function
               && StatusLowering.isStatusFunction(function);
    }

    private boolean hasRun(ExecutableElement method, TypeMirror type) {
        var dependencies = HandlerLowering.dependenciesOf(javac, method.getParameters(), HandlerLowering.isServerHandler(javac, type));

        return !dependencies.isEmpty() && Uses.any(javac, dependencies, javac.declarationOf(method));
    }
}
