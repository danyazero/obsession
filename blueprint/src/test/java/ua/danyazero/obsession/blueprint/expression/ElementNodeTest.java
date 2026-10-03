package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElementNodeTest {
    private static final VariableExpression COUNT = new VariableExpression("count", VariableKind.STATE);
    private static final VariableExpression TOTAL = new VariableExpression("total", VariableKind.STATE);
    private static final VariableExpression PLAIN = new VariableExpression("plain", VariableKind.FIELD);

    @Test
    void build_keepsTagKindAndChildrenInOrder() {
        var first = new TextNode(PLAIN);
        var second = new TextNode(COUNT);

        var node = ElementNode.builder("br", TagKind.VOID).addChild(first).addChild(second).build();

        assertEquals("br", node.tag());
        assertEquals(TagKind.VOID, node.kind());
        assertEquals(java.util.List.of(first, second), node.children());
    }

    @Test
    void built_listsAreImmutable() {
        var node = ElementNode.builder("div", TagKind.NORMAL).build();

        assertThrows(UnsupportedOperationException.class, () -> node.children().add(new TextNode(PLAIN)));
        assertThrows(UnsupportedOperationException.class, () -> node.attributes().clear());
        assertThrows(UnsupportedOperationException.class, () -> node.events().clear());
        assertThrows(UnsupportedOperationException.class, () -> node.styles().clear());
    }

    @Test
    void builtNode_isNotAffectedByLaterBuilderChanges() {
        var builder = ElementNode.builder("div", TagKind.NORMAL);
        var node = builder.build();

        builder.addChild(new TextNode(PLAIN));

        assertTrue(node.children().isEmpty());
    }

    @Test
    void reactiveRefs_collectsFromAttributesEventsStylesAndChildren() {
        var node = ElementNode.builder("div", TagKind.NORMAL)
                .addAttribute(new Attribute("id", "id", new VariableExpression("a", VariableKind.STATE), false))
                .addEvent(new EventAttribute("onclick", "onclick", new VariableExpression("b", VariableKind.STATE)))
                .addStyle(new StyleVariable("--c", new VariableExpression("c", VariableKind.REACTIVE_PROP)))
                .addChild(new TextNode(new VariableExpression("d", VariableKind.STATE)))
                .build();

        assertEquals(Set.of("state:a", "state:b", "prop:c", "state:d"), node.reactiveRefs());
        assertTrue(node.isReactive());
    }

    @Test
    void reactiveRefs_ofStaticElement_isEmpty() {
        var node = ElementNode.builder("div", TagKind.NORMAL)
                .addChild(new TextNode(PLAIN))
                .addAttribute(new Attribute("id", "id", PLAIN, false))
                .build();

        assertTrue(node.reactiveRefs().isEmpty());
    }

    @Test
    void reactiveRefs_mergesDuplicatesFromNestedElements() {
        var inner = ElementNode.builder("span", TagKind.NORMAL).addChild(new TextNode(COUNT)).build();
        var outer = ElementNode.builder("div", TagKind.NORMAL)
                .addChild(inner).addChild(new TextNode(COUNT)).addChild(new TextNode(TOTAL)).build();

        assertEquals(Set.of("state:count", "state:total"), outer.reactiveRefs());
    }
}
