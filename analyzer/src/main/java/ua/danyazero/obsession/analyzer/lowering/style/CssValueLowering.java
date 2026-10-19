package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.Locale;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;

import com.sun.source.tree.Tree;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.style.CssKeyword;
import ua.danyazero.obsession.blueprint.expression.Expression;

class CssValueLowering {
    private final Javac javac;
    private final ValueLowering values;
    private final Diagnostics diagnostics;

    public CssValueLowering(
        Javac javac,
        ValueLowering values,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
    }

    Expression lower(Tree tree, Scope scope) {
        var element = javac.elementOf(scope);
        if (element == null || element.getKind() != ElementKind.ENUM_CONSTANT) {
            return values.lower(tree, scope);
        }
        
        if (element.getEnclosingElement() instanceof TypeElement constantType 
                && !javac.isKeyword(constantType.asType())) {
            return values.lower(tree, scope);
        }

        var keyword = element.getAnnotation(CssKeyword.class);
        if (keyword != null) return Concat.string(keyword.value());

        var keywordValue =  element.getSimpleName().toString()
            .toLowerCase(Locale.ROOT)
            .replace('_', '-');

        return Concat.string(keywordValue);
    }
	
}