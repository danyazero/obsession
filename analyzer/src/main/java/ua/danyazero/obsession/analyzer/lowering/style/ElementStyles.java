package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.ArrayList;
import java.util.List;

import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.ElementAttributes;
import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Key;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;

final class ElementStyles {

	private final StyleRuleRegistry registry;

	ElementStyles(StyleRuleRegistry registry) {
	    this.registry = registry;
	}

	ElementAttributes apply(ElementAttributes attributes, Declarations declarations, String owner) {
	    var fixed = new ArrayList<>(declarations.markers());
		var toggled = new ArrayList<Expression>();
		var variables = new ArrayList<>(attributes.styles());

		declarations.entries().forEach((key, value) -> {
		    if (Concat.isNull(value)) return;

			var coverage = declarations.coverageOf(key.property());
			if (value instanceof LiteralExpression literal) {
			    fixed.add(constantClass(owner, key, literal, coverage));
			} else if (isConstantTree(value)) {
			    toggled.add(classTree(owner, key, value, coverage));
			} else {
			    var rule = registry.mintVariable(owner, key.scope(), key.property(), coverage);
				fixed.add(rule.className());
				variables.add(new StyleVariable("--" + rule.className(), value));
			}
		});

		return new ElementAttributes(
		    withClasses(attributes.attributes(), classesOf(fixed, toggled)),
			attributes.events(),
			variables,
			attributes.mount()
		);
	}

	private Expression classTree(String owner, Key key, Expression tree, int coverage) {
	    if (tree instanceof ConditionExpression condition) {
			return new ConditionExpression(
			    condition.condition(),
				classTree(owner, key, condition.left(), coverage),
				classTree(owner, key, condition.right(), coverage),
				condition.position()
		    );
		}

		if (tree instanceof LiteralExpression literal && !Concat.isNull(literal)) {
    		return Concat.string(constantClass(owner, key, literal, coverage));
		}

		return Concat.string("");
	}

	private String constantClass(String owner, Key key, LiteralExpression literal, int coverage) {
	    var text = Concat.textOf(literal);
					
		return registry.mint(owner, key.scope(), key.property(), text, coverage).className();
	}

	private static Expression classesOf(List<String> fixed, List<Expression> toggled) {
	var pieces = new ArrayList<Expression>();
	if (!fixed.isEmpty()) pieces.add(Concat.string(String.join(" ", fixed)));
	for (var tree : toggled) {
	    pieces.add(pieces.isEmpty() ? tree : spaced(tree));
	}

	return Concat.join(pieces);
	}

	private static Expression spaced(Expression tree) {
    	if (tree instanceof ConditionExpression condition) {
    	    return new ConditionExpression(
                 condition.condition(),
                 spaced(condition.left()),
                 spaced(condition.right()),
                 condition.position()
            );
    	}
     
        if (tree instanceof LiteralExpression literal) {
            var text = Concat.textOf(literal);
            
            return Concat.string(text.isEmpty() ? text : " " + text);
        }
        
		return tree;
	}

	private static List<Attribute> withClasses(List<Attribute> attributes, Expression classes) {
	    if (isEmptyText(classes)) return attributes;

		var merged = new ArrayList<>(attributes);
		for (int i = 0; i < merged.size(); i++) {
		    var attribute = merged.get(i);
			if (attribute.kind() == AttributeKind.CLASS) {
			    merged.set(i, classAttribute(Concat.join(attribute.value(), Concat.string(" "), classes)));

				return merged;
			}
		}
		merged.add(classAttribute(classes));

		return merged;
	}

	private static Attribute classAttribute(Expression value) {
    	return new Attribute("class", "className", value, AttributeKind.CLASS, value.position());
	}

	private static boolean isEmptyText(Expression classes) {
	    return classes instanceof LiteralExpression literal && Concat.textOf(literal).isEmpty();
	}

	private static boolean isConstant(Expression value) {
        return value instanceof LiteralExpression && !Concat.isNull(value);
    }
	
	private static boolean isConstantTree(Expression value) {
        return value instanceof ConditionExpression condition
            && isConstantOrNull(condition.left()) && isConstantOrNull(condition.right());
    }
    
    private static boolean isConstantOrNull(Expression value) {
        return isConstant(value) || Concat.isNull(value) || isConstantTree(value);
    }
	
}