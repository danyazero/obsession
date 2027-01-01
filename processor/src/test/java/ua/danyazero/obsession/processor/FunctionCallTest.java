package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FunctionCallTest {

    private static final String IMPORTS = """
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            import ua.danyazero.obsession.api.action.HandlerStatus;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void staticMethod_isCalledOnTheServer_andIsOneFunctionOfThePage() {
        var result = compile(Map.of(
                "app/model/Format", """
                        package app.model;
                        public class Format {
                            public static int start(int by) { return twice(by) + 1; }
                            private static int twice(int value) { return value * 2; }
                            public static String shown(int count) {
                                var text = "";
                                if (count > 100) text = "many ";
                                text += count;
                                return text;
                            }
                        }
                        """,
                "app/ui/Label", "package app.ui;\n" + IMPORTS + """
                        import app.model.Format;
                        public class Label implements ReactiveComponent {
                            final int score;
                            public Label(int score) { this.score = score; }
                            public ReactiveView render() { return span(Text.of(Format.shown(score))); }
                        }
                        """), """
                import static app.model.Format.shown;
                import app.model.Format;
                import app.ui.Label;
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State int count = Format.start(4);
                    private static int next(int count) { return count + 1; }
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> count = next(count)), Text.of(shown(count)), new Label(count));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("app.Home$$Renderer").orElseThrow();
        assertEquals(2, renderer.split("Format\\.shown\\(self\\.count\\)").length - 1, renderer);

        var bundle = bundleOf(result);
        assertTrue(bundle.contains("Format$shown($count())"), bundle);
        assertTrue(bundle.contains("$count(Home$next($count()));"), bundle);
        assertEquals(1, bundle.split("const Format\\$shown = \\(count\\$\\) =>").length - 1, bundle);
    }

    @Test
    void staticMethodThatReadsASharedConstant_getsThePage() {
        var result = compile(Map.of("app/Limits", """
                package app;
                public record Limits(int min, int max) {
                    public static final Limits SCORE = new Limits(100, 200);
                    public static int clamp(int value) { return Math.max(SCORE.min(), Math.min(SCORE.max(), value)); }
                }
                """), """
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> count++), Text.of(Limits.clamp(count)), count > 2 ? new Row() : null);
                    }
                }
                class Row implements ReactiveComponent {
                    @State int size = Limits.clamp(4);
                    public ReactiveView render() { return span(it -> it.onClick(() -> size++), Text.of(size)); }
                }
                """);

        assertEquals(List.of(), result.errors());

        var bundle = bundleOf(result);
        assertTrue(bundle.contains("const Limits$clamp = (u, value$) => {"), bundle);
        assertTrue(bundle.contains("Limits$clamp(u, $count())"), bundle);
        assertTrue(bundle.contains("(z, u) => ({ size: Limits$clamp(u, 4), ...z })"), bundle);
    }

    @Test
    void overloadedAndGenericMethods_areDifferentFunctions() {
        var result = compile(Map.of(), """
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State int count;
                    @State String name = "";
                    public static String text(int value) { return "n" + value; }
                    public static String text(String value) { return "s" + value; }
                    public static <T> T or(T value, T other) { return value == null ? other : value; }
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> { count++; name += "a"; }), Text.of(text(count)), Text.of(text(or(name, "-"))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var bundle = bundleOf(result);
        assertTrue(bundle.contains("Home$text($count())"), bundle);
        assertTrue(bundle.contains("Home$text$2(Home$or($name(), \"-\"))"), bundle);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            static int total(int by) { return by; }                                                 | OBS-VALUE-FUNCTION-NOT-PUBLIC
            private static int total(int by) { return by; }                                         | OBS-VALUE-FUNCTION-NOT-PUBLIC
            public static int total(int... by) { return 1; }                                        | OBS-VALUE-METHOD-VARARGS
            public static ReactiveView total(int by) { return div(); }                              | OBS-VALUE-METHOD-RESULT
            public static int total(int by) { return Other.back(by); }                              | OBS-STMT-HELPER-RECURSION
            public static int total(int by) { while (by > 0) by--; return by; }                     | OBS-STMT-UNSUPPORTED
            public static int total(int by) { return java.util.Objects.hash(by); }                  | OBS-VALUE-UNSUPPORTED
            public static int total(Object by) { return 1; }                                        | OBS-VALUE-UNSUPPORTED
            public static int total(int by) { return org.junit.jupiter.api.Assertions.fail(); }     | OBS-VALUE-METHOD-OF-LIBRARY
            """)
    void staticMethodThatTheBrowserCannotHave_isReported(String method, String code) {
        var other = method.contains("Other") ? "class Other { static int back(int by) { return Home.total(by); } }" : "";
        var result = compile(Map.of(), """
                @Page(path = "/")
                public class Home implements ReactiveComponent {
                    @State int count;
                    %s
                    public ReactiveView render() { return div(it -> it.onClick(() -> count++), Text.of("" + total(%s))); }
                }
                """.formatted(method, method.contains("Object by") ? "this" : "count") + other);

        assertTrue(result.errors().stream().anyMatch(it -> it.contains(code)), result.errors().toString());
    }

    private Compilation compile(Map<String, String> sources, String home) {
        var all = new HashMap<>(sources);
        all.put("app/Home", "package app;\n" + IMPORTS + home);

        return Compilation.runAndCompile(processor, all);
    }

    private static String bundleOf(Compilation result) {
        var bundle = result.files().stream()
                .filter(it -> it.startsWith("META-INF/obsession/") && it.endsWith(".js"))
                .findFirst()
                .orElseThrow();

        return result.resource(bundle).orElseThrow();
    }
}
