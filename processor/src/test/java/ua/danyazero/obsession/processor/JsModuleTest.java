package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsModuleTest {

    private static final String IMPORTS = """
            package lib;
            import java.util.List;
            import java.util.function.IntConsumer;
            import ua.danyazero.obsession.api.dom.HTMLElement;
            import ua.danyazero.obsession.api.js.*;
            """;

    @Test
    void facade_compilesWithoutErrors() {
        var result = Compilation.runAndCompile(new ObsessionProcessor(), Map.of("lib/Charts", IMPORTS + """
                @JsModule("acme-charts/charts.js")
                public final class Charts {
                    public record Point(String label, double value) { }
                    @JsFunction
                    public static native void draw(HTMLElement el, List<Point> points, IntConsumer onSelect);
                    @JsFunction(name = "isValid", server = Side.JAVA)
                    public static boolean valid(String value) { return !value.isEmpty(); }
                }
                """));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.files().contains("lib.Charts.class"), result.files().toString());
    }

    @Test
    void eachBrokenDeclaration_isReported_alsoInANestedClassAndInAComponent() {
        var result = Compilation.run(new ObsessionProcessor(), IMPORTS + """
                class Outer {
                    @JsModule("charts.js")
                    static class Charts {
                        @JsFunction static native Object read(Object key);
                    }
                }
                """, IMPORTS + """
                import ua.danyazero.obsession.api.Text;
                import ua.danyazero.obsession.api.component.StaticComponent;
                import ua.danyazero.obsession.api.elements.StaticElements;
                import ua.danyazero.obsession.api.view.StaticView;
                class Badge implements StaticComponent {
                    @JsFunction static native void beep();
                    public StaticView render() { return StaticElements.p(Text.of("a")); }
                }
                """);

        assertEquals(
                List.of("OBS-JS-MODULE-PATH", "OBS-JS-FUNCTION-PARAMETER", "OBS-JS-FUNCTION-RESULT", "OBS-JS-FUNCTION-WITHOUT-MODULE"),
                result.errors().stream().map(it -> it.substring(0, it.indexOf(':'))).toList(), result.errors().toString());
    }

    @Test
    void unknownType_hasOnlyTheErrorOfJavac() {
        var result = Compilation.runAndCompile(new ObsessionProcessor(), Map.of("lib/Charts", IMPORTS + """
                @JsModule("acme-charts/charts.js")
                public final class Charts {
                    @JsFunction public static native void draw(List<Missing> points);
                }
                """));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("cannot find symbol"), result.errors().getFirst());
    }
}
