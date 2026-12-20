package ua.danyazero;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ElementsCodegenTest {

    @Test
    void voidElement_hasOnlyFactoriesWithoutChildren() {
        var source = ElementsCodegen.generateReactive(List.of(
                new ElementsReader.Element("br", "VOID", "StaticAttributes", "ReactiveAttributes<HTMLElement>", null)));

        assertEquals(2, source.split("@ElementFactory", -1).length - 1, source);
        assertTrue(source.contains("public static ReactiveView br() {"), source);
        assertTrue(source.contains("public static ReactiveView br(Consumer<ReactiveAttributes<HTMLElement>> attribute) {"), source);
        assertFalse(source.contains("children"), source);
    }

    @Test
    void normalElement_hasFactoriesWithChildren() {
        var source = ElementsCodegen.generateStatic(List.of(
                new ElementsReader.Element("p", "NORMAL", "StaticAttributes", "ReactiveAttributes<HTMLElement>", null)));

        assertEquals(6, source.split("@ElementFactory", -1).length - 1, source);
        assertTrue(source.contains("public static StaticView p(StaticChild... children) {"), source);
    }
}
