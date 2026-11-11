package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class ElementPartsTest {

    @Test
    void staticElement_isPlain() {
        var parts = ElementParts.of(element("p", List.of(attribute("title", lit("a"))), List.of(), List.of(), text(lit("x"))));

        assertTrue(parts.isPlain());
        assertFalse(parts.textBound());
        assertEquals(1, parts.attributes().size());
    }

    @Test
    void dynamicAttribute_moves_fromTheConstantsToTheBindings() {
        var parts = ElementParts.of(element("p",
                List.of(attribute("id", lit("a")), attribute("title", state("t"))), List.of(), List.of()));

        assertEquals(List.of("id"), parts.attributes().stream().map(it -> it.htmlName()).toList());
        assertInstanceOf(AttributeBinding.class, parts.bindings().getFirst());
        assertFalse(parts.isPlain());
    }

    @Test
    void onlyDynamicText_isMarked_butTextBesideOthersIsNot() {
        assertTrue(ElementParts.of(element("p", List.of(), List.of(), List.of(), dynamic())).textBound());
        assertFalse(ElementParts.of(element("p", List.of(), List.of(), List.of(), dynamic(), text(lit("x")))).textBound());
        assertTrue(ElementParts.of(element("p", List.of(), List.of(), List.of(), text(lit("x")))).isPlain());
    }
}
