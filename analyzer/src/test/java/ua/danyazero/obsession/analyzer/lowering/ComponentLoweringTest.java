package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.style.Styles;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LetExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.TypeElement;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ComponentLoweringTest {
    private static final String PRELUDE = """
            import ua.danyazero.obsession.api.Bound;
            import ua.danyazero.obsession.api.Page;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.component.ReactiveComponent;
            import ua.danyazero.obsession.api.component.StaticComponent;
            import ua.danyazero.obsession.api.view.ReactiveView;
            import ua.danyazero.obsession.api.view.StaticView;

            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);
    private final ViewLowering views = mock(ViewLowering.class);
    private final Styles styles = mock(Styles.class);
    private final ElementNode view = ElementNode.builder("view", TagKind.NORMAL, Position.NONE).build();

    { when(views.lower(any(Tree.class), any(Scope.class))).thenReturn(view); }

    @Test
    void reactiveComponent_isMarkedReactive() throws Exception {
        var blueprint = lower("""
                class T implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """);

        assertTrue(blueprint.isReactive());
        assertEquals("T", blueprint.simpleName());
        assertEquals("T", blueprint.qualifiedName());
    }

    @Test
    void page_recordsItsTitleAndLanguage() throws Exception {
        var blueprint = lower("""
                @Page(path = "/", title = "Tasks", lang = "uk")
                class T implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """);

        assertEquals(new PageConfig("/", "Tasks", "uk", List.of()), blueprint.page());
        assertTrue(blueprint.isPage());
    }

    @Test
    void page_withoutAttributes_getsTheDefaults() throws Exception {
        var blueprint = lower("""
                @Page(path = "/")
                class T implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """);

        assertEquals(new PageConfig("/", "", "en", List.of()), blueprint.page());
    }

    @Test
    void componentThatIsNotAPage_hasNoPageConfig() throws Exception {
        var blueprint = lower("""
                class T implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """);
        assertNull(blueprint.page());
        assertFalse(blueprint.isPage());
    }

    @Test
    void component_recordsSourceFile() throws Exception {
        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);

        assertEquals("/T.java", blueprint.sourceFile());
    }

    @Test
    void staticComponent_isNotReactive() throws Exception {
        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);

        assertFalse(blueprint.isReactive());
    }

    @Test
    void nonComponent_throws() throws Exception {
        assertThrows(IllegalStateException.class, () -> lower("""
                class T {
                    public Object render() { return null; }
                }
                """));
    }

    @Test
    void stateFields_areCollectedWithPrintedTypes() throws Exception {
        var blueprint = lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    @State java.util.List<String> names;
                    int plain;
                    public ReactiveView render() { var a = count; var b = names == null; return null; }
                }
                """);

        assertEquals(List.of("count", "names"), blueprint.state().stream().map(it -> it.name()).toList());
        assertEquals(List.of(new TypeRef.Primitive(PrimitiveKind.INT), TypeRef.declared("java.util", "List", TypeRef.declared("java.lang", "String"))), blueprint.state().stream().map(it -> it.type()).toList());
    }

    @Test
    void stateThatTheViewDoesNotUse_isNotCollected() throws Exception {
        var blueprint = lower("""
                class T implements ReactiveComponent {
                    @State int read;
                    @State int viaThis;
                    @State int unused;
                    public ReactiveView render() {
                        var a = read;
                        var b = this.viaThis;
                        return null;
                    }
                }
                """);

        assertEquals(List.of("read", "viaThis"), blueprint.state().stream().map(it -> it.name()).toList());
    }

    @Test
    void initializerOfAnUnusedState_isStillReported() throws Exception {
        stubErrors();

        lower("""
                class T implements ReactiveComponent {
                    @State int a = 1;
                    @State int b = a;
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_STATE_INIT_READS_FIELD), eq("b"), eq("a"));
    }

    @Test
    void initializerOfAPropThatTheViewReads_isKept() throws Exception {
        var blueprint = lower("""
                class T implements ReactiveComponent {
                    String label = "new";
                    String hint = "none";
                    int size;
                    Object unread = new Object();
                    T(String label) { this.label = label; }
                    T(String label, String hint, int size, Object unread) {
                        this.label = label;
                        this.hint = hint;
                        this.size = size;
                        this.unread = unread;
                    }
                    public ReactiveView render() { var a = label; var b = hint; var c = size; return null; }
                }
                """);

        var inits = blueprint.props().stream().filter(it -> it.initializer() != null).toList();
        assertEquals(List.of("label", "hint", "size", "unread"), blueprint.props().stream().map(it -> it.name()).toList());
        assertEquals(List.of("label", "hint"), inits.stream().map(it -> it.name()).toList());
        assertEquals(List.of("new", "none"), inits.stream().map(it -> assertInstanceOf(LiteralExpression.class, it.initializer()).value()).toList());
    }

    @Test
    void noStateFields_givesEmptyState() throws Exception {
        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);

        assertTrue(blueprint.state().isEmpty());
    }

    @Test
    void props_comeFromConstructorBindings() throws Exception {
        var blueprint = lower("""
                class T implements StaticComponent {
                    String label;
                    int unbound;
                    T(String label) { this.label = label; }
                    public StaticView render() { return null; }
                }
                """);

        assertEquals(List.of(new PropField("label", TypeRef.declared("java.lang", "String"), false, null)), blueprint.props());
    }

    @Test
    void constructors_comeFromTheirBindings() throws Exception {
        var blueprint = lower("""
                class T implements StaticComponent {
                    String label;
                    @State int count;
                    T(String label, int start) { this.label = label; this.count = start; }
                    public StaticView render() { return null; }
                }
                """);

        assertEquals(List.of(new ConstructorBinding(
                        List.of("java.lang.String", "int"),
                        List.of(ParameterBinding.of(new Target.Prop("label")), ParameterBinding.of(new Target.StateSeed("count"))))),
                blueprint.constructors());
    }

    @Test
    void loaders_keepTheirNames_andTheErasedTypesOfTheDependencies_inTheOrderOfDeclaration() throws Exception {
        var blueprint = lower("""
                import ua.danyazero.obsession.api.Load;

                class T implements StaticComponent {
                    interface Service<V> { }
                    @State int count;
                    @Load void first(Service<String> service, java.time.Clock clock) { count = 1; }
                    void notALoader(Service<String> service) { }
                    @Load void second() { count++; }
                    public StaticView render() { return null; }
                }
                """);

        assertEquals(List.of(
                        new Loader("first", List.of("T.Service", "java.time.Clock")),
                        new Loader("second", List.of())),
                blueprint.loaders());
    }

    @Test
    void loaderThatTheRendererCanCall_isNotReported() throws Exception {
        lower("""
                import ua.danyazero.obsession.api.Load;

                class T implements StaticComponent {
                    @State int count;
                    int total;
                    @Load void load(java.time.Clock clock) { count = 1; total += 2; count++; }
                    public StaticView render() { return null; }
                }
                """);

        verifyNoInteractions(diagnostics);
    }

    @Test
    void loaderThatReturnsAValue_orIsStatic_private_orOverloaded_isReported() throws Exception {
        lower("""
                import ua.danyazero.obsession.api.Load;

                class T implements StaticComponent {
                    @Load int counted() { return 1; }
                    @Load static void shared() { }
                    @Load private void hidden() { }
                    @Load void twice() { }
                    void twice(int times) { }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_LOADER_NOT_VOID), eq("counted"));
        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_LOADER_STATIC), eq("shared"));
        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_LOADER_PRIVATE), eq("hidden"));
        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_LOADER_OVERLOADED), eq("twice"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "class Base { @State int value = 7; }",
            "class Base { @Bound int value; }",
            "class Base { @ua.danyazero.obsession.api.Load void fetch() { } }",
            "class Base { static final int MAX = 3; }",
            "class Base implements ReactiveComponent { public ReactiveView render() { return null; } }"
    })
    void componentThatExtendsAClass_isReported_forAnyMemberOfTheClass(String base) throws Exception {
        lower("""
                class T extends Base implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """ + base);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_EXTENDS_CLASS), eq("T"), eq("Base"));
    }

    @Test
    void componentThatOnlyImplementsInterfaces_isNotReported() throws Exception {
        lower("""
                class T implements ReactiveComponent, Runnable {
                    public void run() { }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics, never()).error(any(), eq(ErrorCode.COMPONENT_EXTENDS_CLASS), any(Object[].class));
    }

    @Test
    void loaderThatAssignsAProp_isReported_butAnotherMethodIsNot() throws Exception {
        lower("""
                import ua.danyazero.obsession.api.Load;

                class T implements StaticComponent {
                    String label;
                    @State int count;
                    T(String label) { this.label = label; }
                    @Load void load() { label = "a"; this.label += "b"; count = 1; }
                    void rename() { label = "c"; }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.COMPONENT_LOADER_PROP_ASSIGNED), eq("load"), eq("label"));
        verify(diagnostics, never()).error(any(), eq(ErrorCode.COMPONENT_LOADER_PROP_ASSIGNED), eq("load"), eq("count"));
    }

    @Test
    void loaderThatAssignsABoundField_isReported_asForAProp() throws Exception {
        lower("""
                import ua.danyazero.obsession.api.Load;

                class T implements ReactiveComponent {
                    @Bound String value;
                    T(String value) { this.value = value; }
                    @Load void load() { value = "a"; }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_LOADER_PROP_ASSIGNED), eq("load"), eq("value"));
    }

    @Test
    void loaderThatCallsOrReferencesALoader_isReported() throws Exception {
        lower("""
                import ua.danyazero.obsession.api.Load;

                class T implements StaticComponent {
                    @Load void load() { }
                    @Load void again() { this.load(); Runnable later = this::load; later.run(); }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VALUE_LOADER_CALLED), eq("load"));
    }

    @Test
    void componentWithoutLoaders_hasAnEmptyList() throws Exception {
        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);

        assertEquals(List.of(), blueprint.loaders());
    }

    @Test
    void singleReturn_isLoweredIntoView() throws Exception {
        when(views.lower(any(Tree.class), any(Scope.class))).thenReturn(view);

        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);

        assertSame(view, blueprint.view());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void statementThatIsNotADeclaration_isViewShapeError() throws Exception {
        stubErrors();

        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() {
                        var x = 1;
                        System.out.println(x);
                        return null;
                    }
                }
                """);

        assertTrue(blueprint.view().isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_SHAPE), eq(Tree.Kind.EXPRESSION_STATEMENT));
        verifyNoInteractions(views);
    }

    @Test
    void localThatTheViewNeverReads_staysALocalVariableOfTheView_withoutAWarning() throws Exception {
        var blueprint = lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        var title = "Tasks";
                        final long total = count + 1;
                        return null;
                    }
                }
                """);

        var let = assertInstanceOf(LetExpression.class, blueprint.view());
        assertSame(view, let.body());
        assertEquals(List.of("total"), let.bindings().stream().map(LocalBinding::name).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void localOfAValueType_isAccepted() throws Exception {
        stubErrors();

        lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    @State Status status;
                    @State Task task;
                    @State ua.danyazero.obsession.api.list.ReactiveList<Task> tasks;
                    public ReactiveView render() {
                        int a = count;
                        Integer b = count;
                        String c = "n=" + count;
                        var d = status;
                        var e = task;
                        var f = tasks;
                        return null;
                    }
                }
                enum Status { OPEN }
                record Task(String title) { }
                """);

        verify(diagnostics, never()).error(any(), eq(ErrorCode.VIEW_LOCAL_TYPE), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Runnable x = () -> { };|java.lang.Runnable",
            "Object x = count;|java.lang.Object",
            "java.util.List<Integer> x = java.util.List.of(count);|java.util.List<java.lang.Integer>"
    })
    void localThatIsNotAValue_isReported(String declaration) throws Exception {
        stubErrors();
        var parts = declaration.split("\\|");

        lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        %s
                        return null;
                    }
                }
                """.formatted(parts[0]));

        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_LOCAL_TYPE), eq("x"), eq(parts[1]));
    }

    @Test
    void localWithoutAValue_isReported() throws Exception {
        stubErrors();

        lower("""
                class T implements StaticComponent {
                    public StaticView render() {
                        int x;
                        return null;
                    }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_LOCAL_NO_INITIALIZER), eq("x"));
    }

    @Test
    void localWithTheNameOfAField_isReported() throws Exception {
        stubErrors();

        lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() {
                        var count = this.count + 1;
                        return null;
                    }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_LOCAL_FIELD_NAME), eq("count"));
    }

    @Test
    void throwBody_isViewShapeError() throws Exception {
        stubErrors();

        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { throw new RuntimeException(); }
                }
                """);

        assertTrue(blueprint.view().isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_SHAPE), eq(Tree.Kind.THROW));
    }

    @Test
    void rules_comeFromTheStylesOfTheComponent() throws Exception {
        var rule = new CssRule("oabc", RuleScope.PLAIN, "color", "red", 0);
        when(styles.rulesOf("T")).thenReturn(List.of(rule));
    
        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);
    
        assertEquals(List.of(rule), blueprint.rules());
    }

    @Test
    void withoutStyles_givesNoRules() throws Exception {
        var blueprint = lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);
    
        assertTrue(blueprint.rules().isEmpty());
    }

    @Test
    void rules_areReadAfterTheViewIsLowered() throws Exception {
        when(views.lower(any(Tree.class), any(Scope.class))).thenReturn(view);
    
        lower("""
                class T implements StaticComponent {
                    public StaticView render() { return null; }
                }
                """);
    
        var order = inOrder(views, styles);
        order.verify(views).lower(any(Tree.class), any(Scope.class));
        order.verify(styles).rulesOf("T");
    }

    @Test
    void missingRender_isReported() throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        var blueprint = lower("""
                abstract class T implements StaticComponent {
                }
                """);

        assertTrue(blueprint.view().isError());
        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_RENDER_MISSING), eq("T"));
    }

    @Test
    void contentParameterThatIsNeverShown_isReported() throws Exception {
        lower("""
                class T implements StaticComponent {
                    ua.danyazero.obsession.api.view.Element body;
                    T(ua.danyazero.obsession.api.view.Element body) { this.body = body; }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics).warning(any(), eq(ErrorCode.VIEW_SLOT_UNUSED), eq("body"));
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void contentParameter_whenTheViewFailed_isNotReportedAsUnused() throws Exception {
        when(views.lower(any(Tree.class), any(Scope.class))).thenReturn(Expression.ERROR);

        lower("""
                class T implements StaticComponent {
                    ua.danyazero.obsession.api.view.Element body;
                    T(ua.danyazero.obsession.api.view.Element body) { this.body = body; }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics, never()).warning(any(), eq(ErrorCode.VIEW_SLOT_UNUSED), any(Object[].class));
    }

    @Test
    void privateStateField_isReported_atTheField() throws Exception {
        var at = ArgumentCaptor.forClass(TreePath.class);

        lower("""
                class T implements ReactiveComponent {
                    @State private int count;
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(at.capture(), eq(ErrorCode.COMPONENT_FIELD_PRIVATE), eq("count"));
        assertEquals(Tree.Kind.VARIABLE, at.getValue().getLeaf().getKind());
    }

    @Test
    void privateDataProp_isReported() throws Exception {
        lower("""
                class T implements StaticComponent {
                    private final String label;
                    T(String label) { this.label = label; }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_FIELD_PRIVATE), eq("label"));
    }

    @Test
    void privateField_thatTheRendererDoesNotRead_isNotReported() throws Exception {
        lower("""
                class T implements StaticComponent {
                    private final Runnable onSave;
                    private final ua.danyazero.obsession.api.view.Element body;
                    private int plain;
                    T(Runnable onSave, ua.danyazero.obsession.api.view.Element body) { this.onSave = onSave; this.body = body; }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void fieldThatIsNotPrivate_isNotReported() throws Exception {
        lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    protected @State int total;
                    public final String label;
                    T(String label) { this.label = label; }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void stateField_keepsItsInitializer_withAConstantInlined() throws Exception {
        var blueprint = lower("""
                class T implements ReactiveComponent {
                    static final int START = 5;
                    @State int count = 1;
                    @State int start = START;
                    @State boolean open;
                    public ReactiveView render() { var a = count; var b = start; var c = open; return null; }
                }
                """);

        var count = assertInstanceOf(LiteralExpression.class, blueprint.state().get(0).initializer());
        var start = assertInstanceOf(LiteralExpression.class, blueprint.state().get(1).initializer());
        assertEquals(List.of(1, LiteralKind.INT), List.of(count.value(), count.kind()));
        assertEquals(List.of(5, LiteralKind.INT), List.of(start.value(), start.kind()));
        assertNull(blueprint.state().get(2).initializer());
    }

    @Test
    void initializerThatReadsAField_isReported_onceForEachRead() throws Exception {
        stubErrors();

        var blueprint = lower("""
                class T implements ReactiveComponent {
                    @State int a = 1;
                    @State int b = a + this.a;
                    public ReactiveView render() { var x = a; var y = b; return null; }
                }
                """);

        assertTrue(blueprint.state().get(1).initializer().isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.COMPONENT_STATE_INIT_READS_FIELD), eq("b"), eq("a"));
    }

    @Test
    void initializerThatReadsAProp_isReported() throws Exception {
        stubErrors();

        var blueprint = lower("""
                class T implements ReactiveComponent {
                    String label;
                    @State String text = label;
                    T(String label) { this.label = label; }
                    public ReactiveView render() { var x = text; return null; }
                }
                """);

        assertTrue(blueprint.state().getFirst().initializer().isError());
        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_STATE_INIT_READS_FIELD), eq("text"), eq("label"));
    }

    @Test
    void constructorThatAssignsParameters_andDelegatesWithParameters_isNotReported() throws Exception {
        lower("""
                class T implements ReactiveComponent {
                    @State int count = 1;
                    @State String label;
                    String title;
                    T(String label, String title) { super(); this.label = label; this.title = title; }
                    T(String title, String label, int size) { this(label, title); }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics, never()).error(any(), eq(ErrorCode.COMPONENT_CONSTRUCTOR_BODY));
    }

    @Test
    void componentWithoutConstructor_isNotReported() throws Exception {
        lower("""
                class T implements ReactiveComponent {
                    @State int count = 1;
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics, never()).error(any(), eq(ErrorCode.COMPONENT_CONSTRUCTOR_BODY));
    }

    @Test
    void otherStatementOfAConstructor_andAnInitializerBlock_areReported() throws Exception {
        lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    String title;
                    { count = 1; }
                    T(String title, int n) {
                        this.title = title.trim();
                        this.count = 5;
                        if (n > 0) this.count = n;
                        count = n;
                        java.util.Objects.requireNonNull(title);
                    }
                    T() { this("Add", 0); }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics, times(7)).error(any(), eq(ErrorCode.COMPONENT_CONSTRUCTOR_BODY));
    }

    @Test
    void boundField_thatEachConstructorSetsOnce_isNotReported() throws Exception {
        lower("""
                class T implements ReactiveComponent {
                    @Bound String value;
                    String label;
                    T(String value) { this.value = value; }
                    T(String label, String value) { this(value); this.label = label; }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "@Bound static String value; T(String value) { }",
            "@Bound final String value; T(String value) { this.value = value; }",
            "@Bound String value = \"\"; T(String value) { this.value = value; }",
            "@Bound @State String value; T(String value) { this.value = value; }",
            "@Bound String value;",
            "@Bound String value; T(String value) { this.value = value; } T() { }",
            "@Bound String value; T(String value) { this.value = value.trim(); }",
            "@Bound String value; T(String value) { this.value = value; } T() { this(\"\"); }"
    })
    void boundField_thatCannotPointToAFieldOfTheParent_isReported_atTheField(String members) throws Exception {
        var at = ArgumentCaptor.forClass(TreePath.class);

        lower("class T implements ReactiveComponent { " + members + " public ReactiveView render() { return null; } }");

        verify(diagnostics).error(at.capture(), eq(ErrorCode.COMPONENT_BOUND_DECLARATION), eq("value"));
        assertEquals(Tree.Kind.VARIABLE, at.getValue().getLeaf().getKind());
    }

    @Test
    void boundField_ofAStaticComponent_isReported() throws Exception {
        lower("""
                class T implements StaticComponent {
                    @Bound String value;
                    T(String value) { this.value = value; }
                    public StaticView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_BOUND_STATIC), eq("T"));
        verify(diagnostics, never()).error(any(), eq(ErrorCode.COMPONENT_BOUND_DECLARATION), any(Object[].class));
    }

    @Test
    void functionInTheState_isReported_atItsField() throws Exception {
        lower("""
                class T implements ReactiveComponent {
                    @State Runnable action;
                    @State int count;
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_STATE_HANDLER), eq("action"));
        verify(diagnostics, times(1)).error(any(), eq(ErrorCode.COMPONENT_STATE_HANDLER), any(Object[].class));
    }

    @Test
    void boundList_isReported() throws Exception {
        lower("""
                import ua.danyazero.obsession.api.list.ReactiveList;

                class T implements ReactiveComponent {
                    @Bound ReactiveList<String> items;
                    T(ReactiveList<String> items) { this.items = items; }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_BOUND_LIST), eq("items"));
        verify(diagnostics, never()).error(any(), eq(ErrorCode.COMPONENT_BOUND_DECLARATION), any(Object[].class));
    }

    @Test
    void everyNameWithDollar_inTheComponent_isReported() throws Exception {
        lower("""
                import java.util.function.IntUnaryOperator;

                class T implements ReactiveComponent {
                    @State int count$;
                    String plain;
                    record Row$(int id) { }
                    public ReactiveView render() {
                        var open$ = count$ > 0;
                        return null;
                    }
                    void save$(int n$) {
                        try {
                            IntUnaryOperator next = it$ -> it$ + 1;
                        } catch (RuntimeException e$) {
                        }
                    }
                }
                """);

        for (var name : List.of("count$", "Row$", "open$", "save$", "n$", "it$", "e$")) {
            verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_NAME_WITH_DOLLAR), eq(name));
        }
        verify(diagnostics, times(7)).error(any(), eq(ErrorCode.COMPONENT_NAME_WITH_DOLLAR), any());
    }

    @Test
    void nameWithDollar_inALoader_isReported() throws Exception {
        lower("""
                import ua.danyazero.obsession.api.Load;

                class T implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return null; }
                    @Load void load() {
                        int total$ = 1;
                        count = total$;
                    }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_NAME_WITH_DOLLAR), eq("total$"));
    }

    @Test
    void namesWithoutDollar_areNotReported() throws Exception {
        lower("""
                class T implements ReactiveComponent {
                    @State int count;
                    T(int count) { this.count = count; }
                    public ReactiveView render() {
                        var open = count > 0;
                        return null;
                    }
                }
                """);

        verify(diagnostics, never()).error(any(), eq(ErrorCode.COMPONENT_NAME_WITH_DOLLAR), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/tasks", "/tasks/done", "/a-b_c.d~e", "/.well-known"})
    void page_recordsItsPath(String path) throws Exception {
        var blueprint = lower("""
                @Page(path = "%s")
                class T implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """.formatted(path));

        assertEquals(path, blueprint.page().path());
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "tasks", "/tasks/", "//", "/a//b", "/a/./b", "/a/..", "/a b", "/users/{id}", "/a?b", "/caf\u00e9"})
    void page_withAnInvalidPath_isReported(String path) throws Exception {
        lower("""
                @Page(path = "%s")
                class T implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """.formatted(path));

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_PATH_INVALID), eq("T"), eq(path));
    }

    @Test
    void page_withAConstructorWithoutParameters_isNotReported() throws Exception {
        lower("""
                @Page(path = "/")
                class T implements ReactiveComponent {
                    T(int start) { }
                    T() { this(0); }
                    public ReactiveView render() { return null; }
                }
                """);

        verify(diagnostics, never()).error(any(), eq(ErrorCode.PAGE_CONSTRUCTOR_MISSING), any(Object[].class));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "class T implements ReactiveComponent { private T() { } public ReactiveView render() { return null; } }",
            "class T implements ReactiveComponent { T(int start) { } public ReactiveView render() { return null; } }",
            "abstract class T implements ReactiveComponent { public ReactiveView render() { return null; } }"
    })
    void page_thatTheShellCannotMake_isReported(String declaration) throws Exception {
        lower("@Page(path = \"/\")\n" + declaration);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_CONSTRUCTOR_MISSING), eq("T"));
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }

    private ComponentBlueprint lower(String source) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + source);
        var constructors = new Constructors(fx.javac);
        var literals = new LiteralLowering(fx.javac, diagnostics);
        var values = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, constructors, diagnostics), literals, diagnostics);
        var tree = fx.unit.getTypeDecls().getFirst();
        TypeElement type = fx.javac.typeOf(TreePath.getPath(fx.unit, tree)).orElseThrow();

        return LoweredUnits.componentOf(new ComponentLowering(fx.javac, views, values, styles, new Constructors(fx.javac), diagnostics).lower(type));
    }
}
