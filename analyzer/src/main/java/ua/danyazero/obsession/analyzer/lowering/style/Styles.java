package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.List;

import com.sun.source.tree.Tree;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.ElementAttributes;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.CssRule;

public final class Styles {

	private final StyleRuleRegistry registry = new StyleRuleRegistry();
	private final ElementStyles elements = new ElementStyles(registry);
	private final StyleLowering styles;

	public Styles(
	    Javac javac,
		ValueLowering values,
		Diagnostics diagnostics
	) {
	    this.styles = new StyleLowering(javac, values, new CssValueLowering(javac, values, diagnostics), diagnostics);
	}

	public Session session() {
    	return new Session();
	}

	public List<CssRule> rulesOf(String owner) {
	    return registry.rulesOf(owner);
	}
	
	public class Session {
        private final Declarations declarations = new Declarations();
	
        private Session() {}
    	
        public void include(Tree style, Scope scope) {
            styles.lower(style, scope, declarations);
        }

        public ElementAttributes apply(ElementAttributes attributes, String owner) {
            if (declarations.entries().isEmpty() && declarations.markers().isEmpty()) return attributes;

            return elements.apply(attributes, declarations, owner);
        }
	
	}
}