package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.list.RefReads;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.RefRead;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import java.util.Optional;

public class RefLowering {

    private final Javac javac;
    private final VariableLowering variables;
    private final Diagnostics diagnostics;

    public RefLowering(Javac javac, VariableLowering variables, Diagnostics diagnostics) {
        this.javac = javac;
        this.variables = variables;
        this.diagnostics = diagnostics;
    }

    public boolean isRef(Scope scope) {
        return javac.elementOf(scope) instanceof VariableElement variable
               && javac.isRef(variable.asType());
    }

    Expression read(MethodInvocationTree invocation, MemberSelectTree select, ExecutableElement method, Scope scope) {
        var facet = facetOf(method);
        if (facet.isEmpty()) return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
        
        var ref = ref(select.getExpression(), scope);
        if (ref.isError()) return Expression.ERROR;
        
        return new RefRead(ref, facet.get(), javac.positionOf(scope.path()));
    }
    
    Expression ref(Tree tree, Scope scope) {
        var at = scope.at(tree);
        if (
                isName(tree) 
                && javac.elementOf(at) instanceof VariableElement variable
                && javac.isRef(variable.asType())
        ) {
            return variables.lowerVariable(variable, at);
        }
        
        return diagnostics.error(at.path(), ErrorCode.VALUE_REF_SOURCE_UNSUPPORTED, tree);
    }

    private boolean isName(Tree tree) {
        return tree instanceof IdentifierTree
                || tree instanceof MemberSelectTree member
                && Javac.isThis(member.getExpression());
    }

    private Optional<RefFacet> facetOf(ExecutableElement method) {
        return Optional.ofNullable(method.getAnnotation(RefReads.class)).map(RefReads::value);
    }
}