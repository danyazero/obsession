package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class JsModuleChecksTest {

    private static final String TYPES = """
            import java.time.*;
            import java.util.*;
            import java.util.function.*;
            import ua.danyazero.obsession.api.action.ServerHandler;
            import ua.danyazero.obsession.api.component.ReactiveComponent;
            import ua.danyazero.obsession.api.dom.*;
            import ua.danyazero.obsession.api.js.*;
            record Point(String label, double value) { }
            enum Kind { LINE, PIE }
            interface Pick { void pick(int index, Point point); }
            interface Label { String of(Point point); }
            interface Two { void a(); void b(); }
            interface Chart extends Widget { String imageUri(); }
            interface Titled<V> { V title(); }
            class Gauge implements Widget { }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @ParameterizedTest
    @ValueSource(strings = {
            "@JsFunction static native void log(String text);",
            "@JsFunction static native Kind kind();",
            "@JsFunction static native List<Point> read(String key);",
            "@JsFunction static native void at(Instant time, LocalDate day);",
            "@JsFunction static native void draw(HTMLElement el, List<Point> points, Kind kind);",
            "@JsFunction static native void focus(HTMLInputElement el);",
            "@JsFunction static native Widget draw(HTMLElement el);",
            "@JsFunction static native Chart draw(HTMLCanvasElement el, List<Point> points, IntConsumer onSelect);",
            "@JsFunction static native void later(Runnable run);",
            "@JsFunction static native void onPick(IntConsumer index, Consumer<Point> point, Pick pick);",
            "@JsFunction static native void format(Label label, Function<Point, String> text);",
            "@JsFunction(server = Side.JAVA) public static boolean valid(String value) { return true; }",
            "@JsFunction(name = \"$first_1\") static native void first();",
            "@JsFunction(name = \"default\") static native void main();",
            "@JsFunction static native void line(String a); @JsFunction static native void line(String a, int b);",
            "static Object helper(Object value) { return value; }",
            "native void unrelated(Object value);"
    })
    void correctDeclaration_hasNoErrors(String member) throws Exception {
        check("@JsModule(\"acme/charts.js\") public class T { " + member + " }");

        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "@JsFunction native void f();                                   | JS_FUNCTION_NOT_STATIC | f",
            "@JsFunction(server = Side.JAVA) int f() { return 1; }          | JS_FUNCTION_NOT_STATIC | f",
            "@JsFunction static void f() { }                                | JS_FUNCTION_SIDE       | f",
            "@JsFunction(server = Side.NONE) static void f() { }            | JS_FUNCTION_SIDE       | f",
            "@JsFunction(server = Side.JAVA) static native void f();        | JS_FUNCTION_SIDE       | f",
            "@JsFunction(name = \"a-b\") static native void f();            | JS_FUNCTION_NAME       | f,a-b",
            "@JsFunction(name = \"1a\") static native void f();             | JS_FUNCTION_NAME       | f,1a",
            "@JsFunction(name = \"a b\") static native void f();           | JS_FUNCTION_NAME       | 'f,a b'"
    })
    void declarationThatBreaksARule_isAnError(String member, ErrorCode code, String arguments) throws Exception {
        check("@JsModule(\"acme/charts.js\") public class T { " + member + " }");

        verify(diagnostics).error(any(), eq(code), eq((Object[]) arguments.split(",")));
        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Object", "Map<String, String>", "int[]", "String...", "Two", "ServerHandler<Two>", "ServerHandler<String>", "ua.danyazero.obsession.api.action.UnaryHandler<String>", "ReactiveComponent",
            "Consumer<Object>", "Consumer<HTMLElement>", "Supplier<Object>", "Consumer", "List<HTMLElement>", "List<Runnable>"
    })
    void parameterOfAClientFunction_thatCannotGoToJavaScript_isAnError(String type) throws Exception {
        check("@JsModule(\"acme/charts.js\") class T { @JsFunction static native void f(int a, " + type + " b); }");

        verify(diagnostics).error(any(), eq(ErrorCode.JS_FUNCTION_PARAMETER), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = { "HTMLElement", "Runnable", "Consumer<String>", "Object" })
    void parameterOfAnIsomorphicFunction_isOnlyAValue(String type) throws Exception {
        check("@JsModule(\"acme/charts.js\") public class T { @JsFunction(server = Side.JAVA) public static void f(" + type + " a) { } }");

        verify(diagnostics).error(any(), eq(ErrorCode.JS_FUNCTION_PARAMETER), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = { "Object", "HTMLElement", "Runnable", "Map<String, String>", "java.util.concurrent.CompletableFuture<String>", "Gauge", "List<Widget>" })
    void result_thatCannotComeFromJavaScript_isAnError(String type) throws Exception {
        check("@JsModule(\"acme/charts.js\") class T { @JsFunction static native " + type + " f(); }");

        verify(diagnostics).error(any(), eq(ErrorCode.JS_FUNCTION_RESULT), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "String title", "String title, HTMLElement el" })
    void widgetFunctionWithoutAnElementFirst_isAnError(String parameters) throws Exception {
        check("@JsModule(\"acme/charts.js\") class T { @JsFunction static native Widget f(" + parameters + "); }");

        verify(diagnostics).error(any(), eq(ErrorCode.JS_WIDGET_PARAMETER), eq("f"));
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void isomorphicFunction_cannotGiveAWidget() throws Exception {
        check("@JsModule(\"acme/charts.js\") public class T { @JsFunction(server = Side.JAVA) public static Widget f(String a) { return null; } }");

        verify(diagnostics).error(any(), eq(ErrorCode.JS_FUNCTION_RESULT), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "public class T { @JsFunction(server = Side.JAVA) static void f() { } }",
            "class T { @JsFunction(server = Side.JAVA) public static void f() { } }",
            "public class T { @JsFunction(server = Side.JAVA) private static void f() { } }"
    })
    void isomorphicFunctionThatIsNotPublic_isAnError(String type) throws Exception {
        check("@JsModule(\"acme/charts.js\") " + type);

        verify(diagnostics).error(any(), eq(ErrorCode.JS_FUNCTION_NOT_PUBLIC), eq("f"), eq("T"));
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void functionOutsideAModule_isAnError() throws Exception {
        check("class T { @JsFunction static native void f(); }");

        verify(diagnostics).error(any(), eq(ErrorCode.JS_FUNCTION_WITHOUT_MODULE), eq("f"), eq("T"));
        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "interface T extends Widget { }",
            "interface T extends Widget { String imageUri(); void zoom(double factor); List<Point> read(Kind kind, LocalDate day); }",
            "interface T extends Widget { void onPick(IntConsumer index, Function<Point, String> text, Pick pick); }",
            "interface T extends Chart { void reset(); String imageUri(); }",
            "interface T extends Chart, Titled<String> { }",
            "interface Named { String imageUri(); } interface T extends Chart, Named { }",
            "interface T extends Widget { static Object of(Object value) { return value; } static void of() { } }",
            "interface T { Object any(Object value); default void update() { } void a(int a); void a(String a); }",
            "interface T extends Widget { Missing read(Missing value); }"
    })
    void correctInterfaceOfAWidget_hasNoErrors(String type) throws Exception {
        check(type);

        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "interface T extends Widget { void f(int a, Object b); }          | JS_WIDGET_METHOD_PARAMETER  | b,f,T,java.lang.Object",
            "interface T extends Widget { void f(HTMLElement el); }           | JS_WIDGET_METHOD_PARAMETER  | el,f,T,ua.danyazero.obsession.api.dom.HTMLElement",
            "interface T extends Widget { void f(Two two); }                  | JS_WIDGET_METHOD_PARAMETER  | two,f,T,Two",
            "interface T extends Widget { void f(ServerHandler<String> a); }  | JS_WIDGET_METHOD_PARAMETER  | a,f,T,ua.danyazero.obsession.api.action.ServerHandler<java.lang.String>",
            "interface T extends Widget { Object f(); }                       | JS_WIDGET_METHOD_RESULT     | f,T,java.lang.Object",
            "interface T extends Widget { Chart f(); }                        | JS_WIDGET_METHOD_RESULT     | f,T,Chart",
            "interface T extends Chart, Titled<Object> { }                    | JS_WIDGET_METHOD_RESULT     | title,T,java.lang.Object",
            "interface T extends Widget { void update(String a); }            | JS_WIDGET_METHOD_RESERVED   | update,T",
            "interface T extends Widget { default void destroy() { } }        | JS_WIDGET_METHOD_RESERVED   | destroy,T",
            "interface T extends Widget { default int f() { return 1; } }     | JS_WIDGET_METHOD_DEFAULT    | f,T",
            "interface T extends Widget { void f(int a); void f(String a); void f(); } | JS_WIDGET_METHOD_OVERLOADED | T,f",
            "interface T extends Chart { String imageUri(int size); }         | JS_WIDGET_METHOD_OVERLOADED | T,imageUri"
    })
    void interfaceOfAWidget_thatBreaksARule_isAnError(String type, ErrorCode code, String arguments) throws Exception {
        check(type);

        verify(diagnostics).error(any(), eq(code), eq((Object[]) arguments.split(",")));
        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = { "acme/charts.js", "acme-2/Charts.min.js", "a/_x-1.js" })
    void pathOfAGroupAndAFile_isCorrect(String path) throws Exception {
        check("@JsModule(\"" + path + "\") class T { }");

        verifyNoMoreInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "charts.js", "/charts.js", "/acme/charts.js", "./acme/charts.js", "../charts.js", "acme/../charts.js", "acme/lib/charts.js",
            "Acme/charts.js", "acme/charts", "acme/.js", "acme/charts.mjs", "acme/my charts.js", "acme/charts.js?v=1", "acme/charts.js\\n"
    })
    void otherPath_isAnError(String path) throws Exception {
        check("@JsModule(\"" + path + "\") class T { }");

        verify(diagnostics).error(any(), eq(ErrorCode.JS_MODULE_PATH), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void unknownType_isLeftToJavac() throws Exception {
        check("@JsModule(\"acme/charts.js\") class T { @JsFunction static native Missing f(Missing a, List<Missing> b, Consumer<Missing> c); @JsFunction static native Widget g(Missing a); }");

        verifyNoMoreInteractions(diagnostics);
    }

    private void check(String source) throws Exception {
        var fx = JavacFixture.compile(TYPES + source);

        new JsModuleChecks(fx.javac, diagnostics).report(fx.elements.getTypeElement("T"));
    }
}
