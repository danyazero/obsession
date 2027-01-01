package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MethodCallTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            import ua.danyazero.obsession.api.action.HandlerStatus;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            """;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void methodsOfAField_areCalledOnTheServer_andFollowTheStateInTheBrowser() {
        var result = Compilation.run(processor, HEADER + """
                record Score(int id, String text) { }
                class Field implements ReactiveComponent {
                    @State boolean left;
                    final Ref<Score> score;
                    final boolean submitted;
                    Field(Ref<Score> score, boolean submitted) { this.score = score; this.submitted = submitted; }

                    Integer value() {
                        var text = score.get().text();
                        return text.length() == 3 && Integer.parseInt(text) >= 100 && Integer.parseInt(text) <= 200
                                ? Integer.parseInt(text) : null;
                    }
                    boolean invalid() {
                        var text = score.get().text();
                        return value() == null && (text.length() == 3 || submitted || left && !text.isEmpty());
                    }
                    public ReactiveView render() {
                        return div(it -> it.id(invalid() ? "bad" : "").onClick(() -> left = true), Text.of(invalid() ? "100-200" : ""));
                    }
                }
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State ReactiveList<Score> scores;
                    @State boolean submitted;
                    public ReactiveView render() {
                        return div(scores.each(Score::id, it -> new Field(it, submitted)));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        var renderer = result.generatedSource("Field$$Renderer").orElseThrow();
        assertTrue(renderer.contains("ctx.text(self.invalid() ? \"100-200\" : \"\");"), renderer);

        var bundle = bundleOf(result);
        assertTrue(bundle.contains("return method$value() === null && (nonNull(text$).length === 3 || p.submitted() || $left() && !(nonNull(text$).length === 0));"), bundle);
        assertTrue(bundle.contains("u.effect(() => text(e0, method$invalid() ? \"100-200\" : \"\"));"), bundle);
        assertEquals(2, bundle.split("const method\\$").length - 1, bundle);
    }

    @Test
    void componentWithoutState_thatCallsItsMethod_hasItsOwnRenderer() {
        var result = Compilation.run(processor, HEADER + """
                class Label implements ReactiveComponent {
                    final String name;
                    Label(String name) { this.name = name; }
                    String shown(String prefix) {
                        if (name.isEmpty()) return "-";
                        return prefix + name;
                    }
                    public ReactiveView render() { return div(Text.of(shown("#"))); }
                }
                class Plain implements StaticComponent {
                    final int size;
                    Plain(int size) { this.size = size; }
                    int twice() { return size * 2; }
                    public StaticView render() { return ua.danyazero.obsession.api.elements.StaticElements.p(Text.of(twice())); }
                }
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String name = "a";
                    public ReactiveView render() {
                        return div(it -> it.onClick(() -> name = "b"), new Label(name), new Plain(2));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var home = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(home.contains("Label$$Renderer.render(new Label(self.name), ctx, Boundary.id(0));"), home);
        assertTrue(result.generatedSource("Label$$Renderer").orElseThrow().contains("ctx.text(self.shown(\"#\"));"));
        assertTrue(result.generatedSource("Plain$$Renderer").orElseThrow().contains("ctx.text(self.twice());"));
    }

    @Test
    void methodInALocalVariable_inTheContentOfAChild_andInTheHead_isCalledOnThePage() {
        var result = Compilation.run(processor, HEADER + """
                class Box implements ReactiveComponent {
                    final ReactiveChild body;
                    Box(ReactiveChild body) { this.body = body; }
                    public ReactiveView render() { return div(body); }
                }
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    boolean many() { return count > 5; }
                    String title() { return "Home " + count; }
                    @Head HeadView head() { return ua.danyazero.obsession.api.elements.HeadElements.headOf(ua.danyazero.obsession.api.elements.HeadElements.title(title())); }
                    public ReactiveView render() {
                        var many = many();
                        return div(it -> it.onClick(() -> { if (many()) count = 0; count++; }),
                                many ? span(Text.of("many")) : null, new Box(span(Text.of(title()))));
                    }
                }
                """);

        assertEquals(List.of(), result.errors());

        var renderer = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("boolean many$ = self.many();"), renderer);
        assertTrue(renderer.contains("ctx.text(self.title());"), renderer);
        assertTrue(result.generatedSource("Home$$Page").orElseThrow().contains("self.title()"));
    }

    @Test
    void enabledOfAQuery_canCallAMethod() {
        var result = Compilation.run(processor, HEADER + """
                interface Notes { String find(String text); }
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String text = "";
                    final ua.danyazero.obsession.api.query.Query<String> found =
                            ua.danyazero.obsession.api.query.Query.of((Notes notes) -> notes.find(text)).enabled(() -> isReady());
                    boolean isReady() { return text.length() > 2; }
                    public ReactiveView render() { return div(it -> it.onClick(() -> text += "a"), Text.of(found.data())); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("Home$$Page").orElseThrow().contains("() -> self.isReady()"), result.files().toString());
        assertTrue(bundleOf(result).contains("enabled: () => method$isReady()"), bundleOf(result));
    }

    @Test
    void methodThatRenderCalls_canChangeItsLocalVariablesAndParameters() {
        var result = Compilation.run(processor, HEADER + """
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    String message(int by) {
                        var text = "";
                        if (count > 3) text = "many";
                        text += count;
                        by++;
                        return text + by;
                    }
                    public ReactiveView render() { return div(it -> it.onClick(() -> count++), Text.of(message(2))); }
                }
                """);

        assertEquals(List.of(), result.errors());

        var bundle = bundleOf(result);
        assertTrue(bundle.contains("text$ = \"many\";"), bundle);
        assertTrue(bundle.contains("by$ = (by$ + 1) | 0;"), bundle);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            private int total() { return count; }                                          | OBS-VALUE-METHOD-PRIVATE
            ReactiveView total() { return div(); }                                         | OBS-VALUE-METHOD-RESULT
            int total(int... by) { return count; }                                         | OBS-VALUE-METHOD-VARARGS
            int total() { return 1; } int total(int by) { return by; }                     | OBS-VALUE-METHOD-OVERLOADED
            int total() { return count++; }                                                | OBS-VALUE-WRITE-OUTSIDE-HANDLER
            int total() { count = 1; return count; }                                       | OBS-VALUE-WRITE-OUTSIDE-HANDLER
            boolean total() { return HandlerStatus.isPending(this::save); }                | OBS-VALUE-METHOD-STATUS
            int total() { return total(); }                                                | OBS-STMT-HELPER-RECURSION
            int total() { try { return count; } finally { } }                              | OBS-STMT-UNSUPPORTED
            int total() { var count = 1; return count; }                                   | OBS-STMT-LOCAL-FIELD-NAME
            """)
    void methodThatTheRendererCannotCall_isReported(String method, String code) {
        var result = Compilation.run(processor, HEADER + """
                interface Notes { void save(); }
                class Counter implements ReactiveComponent {
                    @State int count;
                    void save(Notes notes) { notes.save(); }
                    %s
                    public ReactiveView render() { return div(it -> it.onClick(this::save), Text.of("" + total())); }
                }
                """.formatted(method));

        assertTrue(result.errors().stream().anyMatch(it -> it.contains(code)), result.errors().toString());
    }

    @Test
    void methodInTheFirstValueOfAField_andInAHeadComponent_isReported() {
        var result = Compilation.run(processor, HEADER + """
                class Counter implements ReactiveComponent {
                    @State int count = first();
                    int first() { return 1; }
                    public ReactiveView render() { return div(Text.of(count)); }
                }
                class Meta implements HeadComponent {
                    String name() { return "a"; }
                    public HeadView render() { return ua.danyazero.obsession.api.elements.HeadElements.title(name()); }
                }
                """);

        assertTrue(result.errors().stream().anyMatch(it -> it.contains("OBS-VALUE-METHOD-CALL-MISPLACED")), result.errors().toString());
        assertTrue(result.errors().stream().anyMatch(it -> it.contains("OBS-VALUE-METHOD-OF-HEAD-COMPONENT")), result.errors().toString());
    }

    private static String bundleOf(Compilation result) {
        var bundle = result.files().stream()
                .filter(it -> it.startsWith("META-INF/obsession/") && it.endsWith(".js"))
                .findFirst()
                .orElseThrow();

        return result.resource(bundle).orElseThrow();
    }
}
