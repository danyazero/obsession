package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.CompoundAssignmentTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.UnaryTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.Bound;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

class LoaderMisuses extends TreePathScanner<Void, Void> {

    private final Javac javac;
    private final Constructors constructors;
    private final Diagnostics diagnostics;
    private final TypeElement owner;
    private final String loader;

    private LoaderMisuses(TypeElement owner, String loader, Javac javac, Constructors constructors, Diagnostics diagnostics) {
        this.owner = owner;
        this.javac = javac;
        this.constructors = constructors;
        this.diagnostics = diagnostics;
        this.loader = loader;
    }

    static void report(TypeElement owner, ExecutableElement loader, Javac javac, Constructors constructors, Diagnostics diagnostics) {
        new LoaderMisuses(owner, loader.getSimpleName().toString(), javac, constructors, diagnostics)
                .scan(javac.pathOf(loader), null);
    }

    @Override
    public Void visitMethodInvocation(MethodInvocationTree tree, Void ignored) {
        reportLoaderUse();
        if (javac.isWidgetRead(javac.elementOf(getCurrentPath()))) {
            diagnostics.error(getCurrentPath(), ErrorCode.JS_WIDGET_REF_OUTSIDE_HANDLER, tree);
        }

        return super.visitMethodInvocation(tree, ignored);
    }

    @Override
    public Void visitMemberReference(MemberReferenceTree tree, Void ignored) {
        reportLoaderUse();

        return super.visitMemberReference(tree, ignored);
    }

    @Override
    public Void visitAssignment(AssignmentTree tree, Void ignored) {
        reportPropWrite(tree.getVariable());

        return super.visitAssignment(tree, ignored);
    }

    @Override
    public Void visitCompoundAssignment(CompoundAssignmentTree tree, Void ignored) {
        reportPropWrite(tree.getVariable());

        return super.visitCompoundAssignment(tree, ignored);
    }

    @Override
    public Void visitUnary(UnaryTree tree, Void ignored) {
        if (isStep(tree.getKind())) reportPropWrite(tree.getExpression());

        return super.visitUnary(tree, ignored);
    }

    private void reportLoaderUse() {
        if (
                javac.elementOf(getCurrentPath()) instanceof ExecutableElement method
                && LoaderLowering.isLoader(method)
                && owner.equals(method.getEnclosingElement())
        ) {
            diagnostics.error(getCurrentPath(), ErrorCode.VALUE_LOADER_CALLED, method.getSimpleName().toString());
        }
    }

    private void reportPropWrite(ExpressionTree target) {
        var path = new TreePath(getCurrentPath(), target);
        var element = javac.elementOf(path);
        if (isPropOfOwner(element)) {
            diagnostics.error(path, ErrorCode.COMPONENT_LOADER_PROP_ASSIGNED, loader, element.getSimpleName().toString());
        }
    }

    private boolean isPropOfOwner(Element element) {
        return element instanceof VariableElement field
               && field.getKind() == ElementKind.FIELD
               && owner.equals(field.getEnclosingElement())
               && (constructors.propOf(owner, field.getSimpleName().toString()).isPresent() || field.getAnnotation(Bound.class) != null);
    }

    private static boolean isStep(Tree.Kind kind) {
        return kind == Tree.Kind.PREFIX_INCREMENT || kind == Tree.Kind.PREFIX_DECREMENT
               || kind == Tree.Kind.POSTFIX_INCREMENT || kind == Tree.Kind.POSTFIX_DECREMENT;
    }
}
