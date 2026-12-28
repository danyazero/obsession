package ua.danyazero.obsession.analyzer.lowering;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.util.ElementFilter;

import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NameChecks {

    private final Javac javac;
    private final Diagnostics diagnostics;

    public NameChecks(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.diagnostics = diagnostics;
    }

    public boolean reportUnresolved(TreePath code) {
        return report(unknownNamesOf(code).stream()
                .filter(it -> !mayBeGenerated(it))
                .toList());
    }

    boolean reportUntyped(TreePath value) {
        return javac.expressionTypeOf(value).getKind() == TypeKind.ERROR && report(unknownNamesOf(value));
    }

    private List<TreePath> unknownNamesOf(TreePath code) {
        var search = new Search();
        search.scan(code, null);

        return List.copyOf(search.found.values());
    }

    private boolean report(List<TreePath> names) {
        for (var v : names) {
            var declarations = declarationsOf(v);
            if (declarations.isEmpty()) {
                diagnostics.error(v, ErrorCode.NAME_UNRESOLVED, v.getLeaf());
            } else {
                diagnostics.error(v, ErrorCode.NAME_ARGUMENTS_MISMATCH, v.getLeaf(), declarations);
            }
        }

        return !names.isEmpty();
    }

    private List<? extends Element> declarationsOf(TreePath name) {
        return switch (name.getLeaf()) {
            case MemberSelectTree method ->
                    javac.methodsOf(javac.expressionTypeOf(new TreePath(name, method.getExpression())), method.getIdentifier());
            case NewClassTree created ->
                    ElementFilter.constructorsIn(javac.elementOf(new TreePath(name, created.getIdentifier())).getEnclosedElements());
            default -> List.of();
        };
    }

    private boolean mayBeGenerated(TreePath name) {
        return name.getLeaf() instanceof MemberSelectTree select
               && isServerObject(javac.elementOf(new TreePath(name, select.getExpression())))
               && declarationsOf(name).isEmpty();
    }

    private boolean isServerObject(Element element) {
        return element instanceof VariableElement parameter
               && parameter.getKind() == ElementKind.PARAMETER
               && parameter.asType() instanceof DeclaredType type
               && (type.asElement().getKind() == ElementKind.CLASS || type.asElement().getKind() == ElementKind.INTERFACE)
               && !type.asElement().toString().startsWith("java.")
               && !type.asElement().toString().startsWith("ua.danyazero.obsession.api.");
    }

    private final class Search extends TreePathScanner<Void, Void> {

        private final Map<Tree, TreePath> found = new LinkedHashMap<>();

        @Override
        public Void visitIdentifier(IdentifierTree tree, Void ignored) {
            if (isMissing(javac.elementOf(getCurrentPath()))) report();

            return null;
        }

        @Override
        public Void visitMemberSelect(MemberSelectTree tree, Void ignored) {
            super.visitMemberSelect(tree, ignored);
            var qualifier = javac.elementOf(new TreePath(getCurrentPath(), tree.getExpression()));
            var isUntyped = qualifier != null && qualifier.asType().getKind() == TypeKind.ERROR;
            if (!isUntyped && !takesUnknownReference(tree) && isMissing(javac.elementOf(getCurrentPath()))) report();

            return null;
        }

        @Override
        public Void visitMemberReference(MemberReferenceTree tree, Void ignored) {
            super.visitMemberReference(tree, ignored);
            if (tree.getMode() != MemberReferenceTree.ReferenceMode.INVOKE) return null;

            var method = javac.elementOf(getCurrentPath());
            if (isMissing(method) || !method.getSimpleName().contentEquals(tree.getName())) report();

            return null;
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree tree, Void ignored) {
            for (var argument : tree.getArguments()) {
                if (argument instanceof MemberReferenceTree) scan(argument, null);
            }

            return super.visitMethodInvocation(tree, null);
        }

        @Override
        public Void visitNewClass(NewClassTree tree, Void ignored) {
            super.visitNewClass(tree, ignored);
            var type = javac.elementOf(new TreePath(getCurrentPath(), tree.getIdentifier()));
            if (type != null && type.getKind() == ElementKind.RECORD && isMissing(javac.elementOf(getCurrentPath()))) report();

            return null;
        }

        private void report() {
            found.putIfAbsent(getCurrentPath().getLeaf(), getCurrentPath());
        }

        private boolean takesUnknownReference(MemberSelectTree select) {
            return getCurrentPath().getParentPath().getLeaf() instanceof MethodInvocationTree call
                   && call.getMethodSelect() == select
                   && call.getArguments().stream().anyMatch(found::containsKey);
        }

        private boolean isMissing(Element element) {
            return element == null
                   || !(element instanceof VariableElement) && element.asType().getKind() == TypeKind.ERROR;
        }
    }
}
