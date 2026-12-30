package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class IsomorphicFunctionTest {

    private static final String FORMS = """
            package lib;
            import ua.danyazero.obsession.api.js.*;
            @JsModule("acme-forms/validators.js")
            public final class Forms {
                public record Rule(int min) { }
                public static final Rule PASSWORD = new Rule(8);
                @JsFunction(server = Side.JAVA) public static String firstError(Rule rule, String value) { return ""; }
                @JsFunction(name = "isValid", server = Side.JAVA) public static boolean valid(Rule rule, String value) { return true; }
                @JsFunction(server = Side.JAVA) public static String trimmed(String value) { return value.trim(); }
            }
            """;

    private static final String ERROR = """
            package parts;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.span;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            import lib.Forms;
            public class Error implements ReactiveComponent {
                public String value;
                public Error(String value) { this.value = value; }
                public ReactiveView render() { return span(Text.of(Forms.firstError(Forms.PASSWORD, value))); }
            }
            """;

    private static final String HOME = """
            package app;
            import static lib.Forms.trimmed;
            import static ua.danyazero.obsession.api.elements.HeadElements.*;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            import lib.Forms;
            interface Accounts { String create(String name); }
            @Page(path = "/")
            class Home implements ReactiveComponent {
                @State String name = trimmed(" Ann ");
                @State ReactiveList<String> names = ReactiveList.of("Ann");
                @Head HeadView head() { return headOf(title(trimmed(" Home "))); }
                public ReactiveView render() {
                    return div(
                            button(it -> it.disabled(!Forms.valid(Forms.PASSWORD, name)).onClick(() -> name = trimmed(name)), Text.of("Trim")),
                            button(it -> it.onClick((Accounts accounts) -> name = trimmed(accounts.create(name))), Text.of("Create")),
                            div(Text.of(names.where(n -> Forms.valid(Forms.PASSWORD, n)).size())),
                            new parts.Error(name));
                }
            }
            """;

    private Compilation result;
    private String renderer;
    private String bundle;

    @BeforeAll
    void compile() {
        result = Compilation.runAndCompile(new ObsessionProcessor(), Map.of("lib/Forms", FORMS, "parts/Error", ERROR, "app/Home", HOME));
        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());

        renderer = result.generatedSource("app.Home$$Renderer").orElseThrow();
        bundle = result.files().stream().filter(it -> it.endsWith(".js")).findFirst().flatMap(result::resource).orElseThrow();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "!Forms.valid(Forms.PASSWORD, self.name)",
            "Forms.firstError(Forms.PASSWORD, self.name)",
            "-> Forms.valid(Forms.PASSWORD, n$)"
    })
    void renderer_callsTheJavaMethod_alsoForAComponentOfAnotherPackage(String expected) {
        assertTrue(result.files().contains("app.Home$$Renderer.class"), result.files().toString());
        assertTrue(renderer.contains(expected), renderer);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "import { firstError as _x0, isValid as _x1, trimmed as _x2 } from \"./js/acme-forms/validators.js\";",
            "!(_x1(u.constant(\"lib.Forms#PASSWORD\"), $name()) ?? null)",
            "_x0(u.constant(\"lib.Forms#PASSWORD\"), $name()) ?? null",
            "(n$) => _x1(u.constant(\"lib.Forms#PASSWORD\"), n$) ?? null",
            "$name(_x2($name()) ?? null);"
    })
    void bundle_callsTheFunctionOfTheModule(String expected) {
        assertTrue(bundle.contains(expected), bundle);
    }

    @Test
    void statementWithADependency_callsTheJavaMethodOnTheServer() {
        var actions = result.generatedSource("app.Home$$Actions").orElseThrow();

        assertTrue(actions.contains("lib.Forms.trimmed(accounts$.create(name$))"), actions);
        assertEquals(bundle.indexOf("_x2("), bundle.lastIndexOf("_x2("), bundle);
    }

    @Test
    void headOfThePage_callsTheJavaMethod() {
        var shell = result.generatedSource("app.Home$$Page").orElseThrow();

        assertTrue(shell.contains("Forms.trimmed(\" Home \")"), shell);
    }
}
