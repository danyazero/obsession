package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.Position;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElementNodeTest {
    private static final VariableExpression COUNT = new VariableExpression("count", VariableKind.STATE, Position.NONE);
    private static final VariableExpression TOTAL = new VariableExpression("total", VariableKind.STATE, Position.NONE);
    private static final VariableExpression PLAIN = new VariableExpression("plain", VariableKind.FIELD, Position.NONE);

    @Test
    void build_keepsTagKindAndChildrenInOrder() {
        var first = new TextNode(PLAIN, Position.NONE);
        var second = new TextNode(COUNT, Position.NONE);

        var node = ElementNode.builder("br", TagKind.VOID, Position.NONE).addChild(first).addChild(second).build();

        assertEquals("br", node.tag());
        assertEquals(TagKind.VOID, node.kind());
        assertEquals(java.util.List.of(first, second), node.children());
    }

    @Test
    void built_listsAreImmutable() {
        var node = ElementNode.builder("div", TagKind.NORMAL, Position.NONE).build();

        assertThrows(UnsupportedOperationException.class, () -> node.children().add(new TextNode(PLAIN, Position.NONE)));
        assertThrows(UnsupportedOperationException.class, () -> node.attributes().clear());
        assertThrows(UnsupportedOperationException.class, () -> node.events().clear());
        assertThrows(UnsupportedOperationException.class, () -> node.styles().clear());
    }

    @Test
    void builtNode_isNotAffectedByLaterBuilderChanges() {
        var builder = ElementNode.builder("div", TagKind.NORMAL, Position.NONE);
        var node = builder.build();

        builder.addChild(new TextNode(PLAIN, Position.NONE));

        assertTrue(node.children().isEmpty());
    }

    @Test
    void reactiveRefs_collectsFromAttributesEventsStylesAndChildren() {
        var node = ElementNode.builder("div", TagKind.NORMAL, Position.NONE)
                .addAttribute(new Attribute("id", "id", new VariableExpression("a", VariableKind.STATE, Position.NONE), AttributeKind.VALUE, Position.NONE))
                .addEvent(new EventAttribute("onclick", "onclick", true, new VariableExpression("b", VariableKind.STATE, Position.NONE), Position.NONE))
                .addStyle(new StyleVariable("--c", new VariableExpression("c", VariableKind.REACTIVE_PROP, Position.NONE)))
                .addChild(new TextNode(new VariableExpression("d", VariableKind.STATE, Position.NONE), Position.NONE))
                .build();

        assertEquals(Set.of("state:a", "state:b", "prop:c", "state:d"), node.reactiveRefs());
        assertTrue(node.isReactive());
    }

    @Test
    void reactiveRefs_ofStaticElement_isEmpty() {
        var node = ElementNode.builder("div", TagKind.NORMAL, Position.NONE)
                .addChild(new TextNode(PLAIN, Position.NONE))
                .addAttribute(new Attribute("id", "id", PLAIN, AttributeKind.VALUE, Position.NONE))
                .build();

        assertTrue(node.reactiveRefs().isEmpty());
    }

    @Test
    void reactiveRefs_mergesDuplicatesFromNestedElements() {
        var inner = ElementNode.builder("span", TagKind.NORMAL, Position.NONE).addChild(new TextNode(COUNT, Position.NONE)).build();
        var outer = ElementNode.builder("div", TagKind.NORMAL, Position.NONE)
                .addChild(inner).addChild(new TextNode(COUNT, Position.NONE)).addChild(new TextNode(TOTAL, Position.NONE)).build();

        assertEquals(Set.of("state:count", "state:total"), outer.reactiveRefs());
    }
}
