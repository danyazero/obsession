package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class BindingsTest {

    @Test
    void dynamicAttribute_isOnlyInTheBindings_andConstantOnesStayInTheElement() {
        var view = element("a", List.of(attribute("href", lit("/")), attribute("title", state("title"))), List.of(), List.of());

        var element = bound(plan(view).roots().getFirst());

        assertEquals(List.of("href"), element.attributes().stream().map(it -> it.htmlName()).toList());
        var binding = assertInstanceOf(AttributeBinding.class, element.bindings().getFirst());
        assertEquals("title", binding.attribute().htmlName());
        assertTrue(binding.reactive());
    }

    @Test
    void dynamicStyle_isABinding() {
        var view = element("div", List.of(), List.of(), List.of(new StyleVariable("--w", state("width"))));

        var element = bound(plan(view).roots().getFirst());

        assertTrue(element.styles().isEmpty());
        assertEquals("--w", assertInstanceOf(StyleBinding.class, element.bindings().getFirst()).style().name());
    }

    @Test
    void eventHandler_isABinding() {
        var element = bound(plan(clickable("button")).roots().getFirst());

        assertInstanceOf(EventBinding.class, element.bindings().getFirst());
    }

    @Test
    void textThatIsTheOnlyChild_isABindingOfTheElement_andTheElementHasNoChildren() {
        var element = bound(plan(element("span", List.of(), List.of(), List.of(), dynamic())).roots().getFirst());

        var binding = assertInstanceOf(TextContentBinding.class, element.bindings().getFirst());
        assertTrue(binding.reactive());
        assertTrue(element.children().isEmpty());
    }

    @Test
    void valueThatIsNotReactive_isStillABinding() {
        var view = element("p", List.of(attribute("title", prop("title"))), List.of(), List.of());

        var binding = assertInstanceOf(AttributeBinding.class, bound(plan(view).roots().getFirst()).bindings().getFirst());

        assertFalse(binding.reactive());
    }

    @Test
    void bindingsOfOneElement_followAFixedOrder() {
        var view = element("button", List.of(attribute("title", state("t"))), List.of(click()),
                List.of(new StyleVariable("--w", state("w"))), dynamic());

        var bindings = bound(plan(view).roots().getFirst()).bindings();

        assertInstanceOf(AttributeBinding.class, bindings.get(0));
        assertInstanceOf(StyleBinding.class, bindings.get(1));
        assertInstanceOf(EventBinding.class, bindings.get(2));
        assertInstanceOf(TextContentBinding.class, bindings.get(3));
    }

    @Test
    void staticTextOnly_isNotABinding() {
        var view = element("p", List.of(), List.of(), List.of(), text(lit("x")));

        assertInstanceOf(PlainElement.class, plan(view).roots().getFirst());
    }

    @Test
    void eventBinding_passesOnTheDelegatedFlag_ofEachEvent() {
        var view = element("input", List.of(), List.of(click(), focus()), List.of());

        var bindings = bound(plan(view).roots().getFirst()).bindings();

        assertTrue(assertInstanceOf(EventBinding.class, bindings.get(0)).delegated());
        assertFalse(assertInstanceOf(EventBinding.class, bindings.get(1)).delegated());
    }
}
