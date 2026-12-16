package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.Owner;

import javax.lang.model.util.Elements;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public final class JavacFixture {
    public final Javac javac;
    public final Trees trees;
    public final Elements elements;
    public final CompilationUnitTree unit;

    private JavacFixture(Javac javac, Trees trees, Elements elements, CompilationUnitTree unit) {
        this.javac = javac;
        this.trees = trees;
        this.elements = elements;
        this.unit = unit;
    }

    public static JavacFixture compile(String source) throws Exception {
        return compile(source, List.of());
    }

    public static JavacFixture compile(String source, List<String> options) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var file = new SimpleJavaFileObject(URI.create("string:///T.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignore) { return source; }
        };

        var task = (JavacTask) compiler.getTask(null, null, null, javacOptions(options), null, List.of(file));
        var unit = task.parse().iterator().next();
        task.analyze();

        return new JavacFixture(
                new Javac(Trees.instance(task), task.getTypes(), task.getElements()),
                Trees.instance(task), task.getElements(), unit);
    }

    private static List<String> javacOptions(List<String> options) {
        var all = new ArrayList<>(List.of("-proc:none"));
        all.addAll(options);

        return all;
    }

    public TreePath statementOf(String method, int index) {
        var result = new Object() { TreePath path; };
        new TreePathScanner<Void, Void>() {
            @Override public Void visitMethod(MethodTree tree, Void p) {
                if (tree.getName().contentEquals(method)) {
                    var body = new TreePath(getCurrentPath(), tree.getBody());
                    result.path = new TreePath(body, tree.getBody().getStatements().get(index));
                }
                return super.visitMethod(tree, p);
            }
        }.scan(unit, null);

        return result.path;
    }

    public Scope scopeOfCall(String method) {
        var result = new Object() { Scope scope; };
        new TreePathScanner<Void, Void>() {
            @Override public Void visitMethodInvocation(MethodInvocationTree call, Void p) {
                if (call.getMethodSelect() instanceof MemberSelectTree select && select.getIdentifier().contentEquals(method)) {
                    result.scope = new Scope(new Owner("T", false), getCurrentPath());
                }
                return super.visitMethodInvocation(call, p);
            }
        }.scan(unit, null);

        return result.scope;
    }

    public Scope scopeOfDeclaration(String name) {
        var result = new Object() { Scope scope; };
        new TreePathScanner<Void, Void>() {
            @Override public Void visitVariable(VariableTree v, Void p) {
                if (v.getName().contentEquals(name)) result.scope = new Scope(new Owner("T", false), getCurrentPath());
                return super.visitVariable(v, p);
            }
        }.scan(unit, null);

        return result.scope;
    }

    public Scope scopeOfInitializer(String name) {
        var result = new Object() { Scope scope; };
        new TreePathScanner<Void, Void>() {
            @Override public Void visitVariable(VariableTree v, Void p) {
                if (v.getName().contentEquals(name) && v.getInitializer() != null) {
                    var path = new TreePath(getCurrentPath(), v.getInitializer());
                    result.scope = new Scope(new Owner("T", false), path);
                }
                return super.visitVariable(v, p);
            }
        }.scan(unit, null);

        return result.scope;
    }

    public Scope scopeOfAssignment() {
        var result = new Object() { Scope scope; };
        new TreePathScanner<Void, Void>() {
            @Override public Void visitAssignment(AssignmentTree a, Void p) {
                if (result.scope == null) result.scope = new Scope(new Owner("T", false), getCurrentPath());
                return super.visitAssignment(a, p);
            }
        }.scan(unit, null);

        return result.scope;
    }

    public Scope scopeOfCompoundAssignment() {
        var result = new Object() { Scope scope; };
        new TreePathScanner<Void, Void>() {
            @Override public Void visitCompoundAssignment(CompoundAssignmentTree a, Void p) {
                if (result.scope == null) result.scope = new Scope(new Owner("T", false), getCurrentPath());
                return super.visitCompoundAssignment(a, p);
            }
        }.scan(unit, null);

        return result.scope;
    }
}
