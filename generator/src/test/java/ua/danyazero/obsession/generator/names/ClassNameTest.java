package ua.danyazero.obsession.generator.names;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ClassNameTest {

    @Test
    void renderer_isInThePackageOfTheComponent() {
        var renderer = ClassName.renderer("app.ui.Counter");

        assertEquals(new ClassName("app.ui", "Counter$$Renderer"), renderer);
        assertEquals("app.ui.Counter$$Renderer", renderer.qualifiedName());
    }

    @Test
    void pageShell_isInThePackageOfThePage() {
        assertEquals("app.Home$$Page", ClassName.page("app.Home").qualifiedName());
    }

    @Test
    void componentInTheUnnamedPackage_hasARendererThere() {
        var renderer = ClassName.renderer("Counter");

        assertEquals("", renderer.packageName());
        assertEquals("Counter$$Renderer", renderer.qualifiedName());
    }
}
