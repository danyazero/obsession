package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;

import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.style.CssFormat;
import ua.danyazero.obsession.api.style.CssKeyword;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

class CssValueLowering {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");
    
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
        if (tree instanceof MethodInvocationTree invocation) return factory(invocation, scope);
        
        return constant(tree, scope);
    }

    private Expression factory(MethodInvocationTree invocation, Scope scope) {
        var format = javac.elementOf(scope) instanceof ExecutableElement method
            ? method.getAnnotation(CssFormat.class)
            : null;

        if (format == null) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
        }

        var arguments = new ArrayList<Expression>();
        for (var argument : invocation.getArguments()) {
            var at = scope.at(argument);
            var value = lower(argument, at);
            if (mismatches(format.pattern(), value)) 
                return diagnostics.error(at.path(), ErrorCode.STYLE_VALUE_PATTERN_MISMATCH, argument, format.pattern());
            arguments.add(value);
        }

        return Concat.join(pieces(format.value(), arguments));
    }

    private static List<Expression> pieces(String template, List<Expression> arguments) {
        var pieces = new ArrayList<Expression>();
        var matcher = PLACEHOLDER.matcher(template);
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                pieces.add(Concat.string(template.substring(last, matcher.start())));
            }
            pieces.add(arguments.get(Integer.parseInt(matcher.group(1))));
            last = matcher.end();
        }
        if (last < template.length()) {
            pieces.add(Concat.string(template.substring(last)));
        }
    
        return pieces;
    }

	private Expression constant(Tree tree, Scope scope) {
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
    
	static boolean mismatches(String pattern, Expression argument) {
	    return !pattern.isEmpty() 
	            && argument instanceof LiteralExpression literal
    		    && literal.kind() == LiteralKind.STRING
    		    && !Pattern.matches(pattern, Concat.textOf(literal));
	}
	
}