package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record ElementParts(
        List<Attribute> attributes,
        List<StyleVariable> styles,
        List<Binding> bindings,
        boolean textBound
) {

    static ElementParts of(ElementNode element) {
        var onlyText = onlyDynamicText(element);
        var attributes = new ArrayList<Attribute>();
        var styles = new ArrayList<StyleVariable>();
        var bindings = new ArrayList<Binding>();

        for (var attribute : element.attributes()) {
            if (Constant.is(attribute.value())) {
                attributes.add(attribute);
            } else {
                bindings.add(new AttributeBinding(attribute));
            }
        }

        for (var style : element.styles()) {
            if (Constant.is(style.value())) {
                styles.add(style);
            } else {
                bindings.add(new StyleBinding(style));
            }
        }

        for (var event : element.events()) {
            bindings.add(new EventBinding(event));
        }

        onlyText.ifPresent(textNode -> bindings.add(
                new TextContentBinding(textNode.value())
        ));

        return new ElementParts(
                attributes,
                styles,
                bindings,
                onlyText.isPresent()
        );
    }

    boolean isPlain() {
        return bindings.isEmpty();
    }

    private static Optional<TextNode> onlyDynamicText(ElementNode element) {
        var children = element.children();

        return children.size() == 1
               && children.getFirst() instanceof TextNode text
               && !text.isStatic()
                ? Optional.of(text)
                : Optional.empty();
    }
}
