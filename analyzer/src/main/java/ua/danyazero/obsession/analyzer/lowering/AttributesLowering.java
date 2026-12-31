package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import java.util.ArrayList;
import ua.danyazero.obsession.analyzer.CallChainWalker;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.style.Styles;
import ua.danyazero.obsession.analyzer.lowering.style.Styles.Session;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.WidgetMount;

public class AttributesLowering {

    private final AttributeLowering attributeLowering;
    private final Styles styles;
    private final Diagnostics diagnostics;

    public AttributesLowering(
        AttributeLowering attributeLowering,
        Styles styles,
        Diagnostics diagnostics
    ) {
        this.attributeLowering = attributeLowering;
        this.styles = styles;
        this.diagnostics = diagnostics;
    }

    public ElementAttributes lower(
        LambdaExpressionTree attributesTree, Scope scope) {
        var body = attributesTree.getBody();

        if (body instanceof BlockTree) {
            diagnostics.error(scope.path(), ErrorCode.VIEW_ATTRIBUTES_NOT_A_CHAIN);

            return ElementAttributes.EMPTY;
        }

        var attributes = new ArrayList<Attribute>();
        var events = new ArrayList<EventAttribute>();
        var variables = new ArrayList<StyleVariable>();
        var mounts = new ArrayList<WidgetMount>();
        var session = styles.session();

        new CallChainWalker(body, scope) {
            @Override
            protected void next(MethodInvocationTree tree, Scope scope) {
                if (attributeLowering.isStyle(scope)) {
                    style(tree, scope, session);
                    return;
                }
                
                var attribute = attributeLowering.lower(tree, scope);
                if (attribute.isError()) return;

                switch (attribute) {
                    case Attribute v -> attributes.add(v);
                    case EventAttribute v -> events.add(v);
                    case StyleVariable v -> variables.add(v);
                    case WidgetMount ignored when !mounts.isEmpty() -> diagnostics.error(scope.path(), ErrorCode.JS_WIDGET_REPEATED);
                    case WidgetMount v -> mounts.add(v);
                    default -> diagnostics.error(scope.path(), ErrorCode.VIEW_ATTRIBUTE_UNSUPPORTED, tree.getMethodSelect());
                }
            }
        }.walk();

        return session.apply(
            new ElementAttributes(attributes, events, variables, mounts.isEmpty() ? null : mounts.getFirst()),
            scope.owner().getQualifiedName()
        );
    }

	private void style(MethodInvocationTree tree, Scope scope, Session session) {
	    if (tree.getArguments().isEmpty()) {
			diagnostics.error(scope.path(), ErrorCode.VIEW_STYLE_EMPTY, tree);
			return;
		}

		for (var style : tree.getArguments()) {
			session.include(style, scope.at(style));
		}
	}
}
