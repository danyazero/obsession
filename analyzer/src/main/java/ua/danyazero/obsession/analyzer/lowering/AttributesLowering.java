package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import java.util.ArrayList;
import ua.danyazero.obsession.analyzer.CallChainWalker;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;

public class AttributesLowering {

    private final AttributeLowering attributeLowering;
    private final Diagnostics diagnostics;

    public AttributesLowering(
        AttributeLowering attributeLowering,
        Diagnostics diagnostics
    ) {
        this.attributeLowering = attributeLowering;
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
        var styles = new ArrayList<StyleVariable>();

        new CallChainWalker(body, scope) {
            @Override
            protected void next(MethodInvocationTree tree, Scope scope) {
                var attribute = attributeLowering.lower(tree, scope);
                if (attribute.isError()) return;

                switch (attribute) {
                    case Attribute v -> attributes.add(v);
                    case EventAttribute v -> events.add(v);
                    case StyleVariable v -> styles.add(v);
                    default -> diagnostics.error(scope.path(), ErrorCode.VIEW_ATTRIBUTE_UNSUPPORTED, tree.getMethodSelect());
                }
            }
        }.walk();

        return new ElementAttributes(attributes, events, styles);
    }
}
