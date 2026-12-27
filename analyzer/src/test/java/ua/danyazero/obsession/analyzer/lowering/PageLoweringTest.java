package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.PageConfig;
import ua.danyazero.obsession.blueprint.PageParam;
import ua.danyazero.obsession.blueprint.ParamType;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PageLoweringTest {

    private static final String PRELUDE = """
            import ua.danyazero.obsession.api.Bound;
            import ua.danyazero.obsession.api.NotRequired;
            import ua.danyazero.obsession.api.Page;
            import ua.danyazero.obsession.api.component.ReactiveComponent;
            import ua.danyazero.obsession.api.view.ReactiveView;

            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    { when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR); }

    @Test
    void params_ofThePathAndOfTheQuery_areTheParametersOfTheConstructor_inTheirOrder() throws Exception {
        var page = lower("""
                @Page(path = "/projects/{project}/tasks/{id}")
                class T implements ReactiveComponent {
                    enum Tab { ALL, DONE }
                    T(String project, long id, int page, Integer size, Long after, boolean open, Boolean pinned, Tab tab) { }
                    public ReactiveView render() { return null; }
                }
                """);

        assertEquals(List.of(
                new PageParam("project", PageParam.Source.PATH, new ParamType.StringType()),
                new PageParam("id", PageParam.Source.PATH, new ParamType.LongType()),
                new PageParam("page", PageParam.Source.QUERY, new ParamType.IntType()),
                new PageParam("size", PageParam.Source.QUERY, new ParamType.IntType()),
                new PageParam("after", PageParam.Source.QUERY, new ParamType.LongType()),
                new PageParam("open", PageParam.Source.QUERY, new ParamType.BooleanType()),
                new PageParam("pinned", PageParam.Source.QUERY, new ParamType.BooleanType()),
                new PageParam("tab", PageParam.Source.QUERY, new ParamType.EnumType("T.Tab"))
        ), page.params());
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void queryParam_withNotRequired_isAnOptionalQueryParam() throws Exception {
        var page = lower("""
                @Page(path = "/tasks/{id}")
                class T implements ReactiveComponent {
                    enum Tab { ALL, DONE }
                    T(long id, @NotRequired String sort, @NotRequired Integer page, @NotRequired Tab tab, String owner) { }
                    public ReactiveView render() { return null; }
                }
                """);

        assertEquals(List.of(
                new PageParam("id", PageParam.Source.PATH, new ParamType.LongType()),
                new PageParam("sort", PageParam.Source.OPTIONAL_QUERY, new ParamType.StringType()),
                new PageParam("page", PageParam.Source.OPTIONAL_QUERY, new ParamType.IntType()),
                new PageParam("tab", PageParam.Source.OPTIONAL_QUERY, new ParamType.EnumType("T.Tab")),
                new PageParam("owner", PageParam.Source.QUERY, new ParamType.StringType())
        ), page.params());
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void pathParam_withNotRequired_isReported() throws Exception {
        lower("""
                @Page(path = "/tasks/{id}")
                class T implements ReactiveComponent {
                    T(@NotRequired Long id) { }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_PARAM_NOT_REQUIRED_PATH), eq("id"), eq("T"));
    }

    @Test
    void queryParamOfAPrimitiveType_withNotRequired_isReported_withItsBoxedType() throws Exception {
        lower("""
                @Page(path = "/")
                class T implements ReactiveComponent {
                    T(@NotRequired int page) { }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_PARAM_NOT_REQUIRED_PRIMITIVE), eq("page"), eq("T"), eq("int"), eq("java.lang.Integer"));
    }

    @Test
    void pageWithoutConstructorParameters_hasNoParams_andAPrivateConstructorIsNotCounted() throws Exception {
        var page = lower("""
                @Page(path = "/")
                class T implements ReactiveComponent {
                    private T(int start) { }
                    T() { this(0); }
                    public ReactiveView render() { return null; }
                }
                """);

        assertEquals(new PageConfig("/", "", "en", List.of()), page);
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void componentWithoutPage_hasNoPageConfig() throws Exception {
        assertNull(lower("""
                class T implements ReactiveComponent {
                    T(Runnable onDone) { }
                    public ReactiveView render() { return null; }
                }
                """));
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void paramOfThePath_thatTheConstructorDoesNotHave_isReported_once() throws Exception {
        lower("""
                @Page(path = "/tasks/{id}/{slug}/{id}")
                class T implements ReactiveComponent {
                    T(String slug) { }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_PATH_PARAM_UNKNOWN), eq("T"), eq("id"));
        verify(diagnostics, times(1)).error(any(), eq(ErrorCode.PAGE_PATH_PARAM_UNKNOWN), any(Object[].class));
    }

    @Test
    void paramThatIsTwiceInThePath_isReported() throws Exception {
        lower("""
                @Page(path = "/{id}/copy/{id}")
                class T implements ReactiveComponent {
                    T(long id) { }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_PATH_PARAM_DUPLICATE), eq("T"), eq("id"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"double", "char", "java.util.List<String>", "Runnable", "Item", "Object"})
    void paramOfATypeThatTheUrlCannotGive_isReported(String type) throws Exception {
        lower("""
                record Item(String name) { }

                @Page(path = "/")
                class T implements ReactiveComponent {
                    T(%s value) { }
                    public ReactiveView render() { return null; }
                }
                """.formatted(type));

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_PARAM_TYPE), eq("value"), eq("T"), any());
    }

    @Test
    void pageWithTwoConstructorsThatAreNotPrivate_isReported() throws Exception {
        var page = lower("""
                @Page(path = "/")
                class T implements ReactiveComponent {
                    T(int start) { }
                    T() { this(0); }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_CONSTRUCTOR_AMBIGUOUS), eq("T"), eq(2));
        assertEquals(List.of(), page.params());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "class T implements ReactiveComponent { private T() { } public ReactiveView render() { return null; } }",
            "abstract class T implements ReactiveComponent { public ReactiveView render() { return null; } }"
    })
    void pageThatTheShellCannotMake_isReported(String declaration) throws Exception {
        lower("@Page(path = \"/\")\n" + declaration);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_CONSTRUCTOR_MISSING), eq("T"));
    }

    @Test
    void boundFieldOfAPage_isReported() throws Exception {
        lower("""
                @Page(path = "/{name}")
                class T implements ReactiveComponent {
                    @Bound String name;
                    T(String name) { this.name = name; }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_BOUND), eq("T"), eq("name"));
    }

    @Test
    void pageWithAnInvalidPath_isReported_andItsParametersAreNotChecked() throws Exception {
        var page = lower("""
                @Page(path = "/tasks/{id")
                class T implements ReactiveComponent {
                    T(double id) { }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_PATH_INVALID), eq("T"), eq("/tasks/{id"));
        verify(diagnostics, times(1)).error(any(), any(), any(Object[].class));
        assertEquals(List.of(), page.params());
    }

    private PageConfig lower(String source) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + source);
        var tree = fx.unit.getTypeDecls().stream()
                .filter(it -> it instanceof com.sun.source.tree.ClassTree type && type.getSimpleName().contentEquals("T"))
                .findFirst()
                .orElseThrow();
        var type = fx.javac.typeOf(TreePath.getPath(fx.unit, tree)).orElseThrow();

        return new PageLowering(fx.javac, diagnostics).lower(type);
    }
}
