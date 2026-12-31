package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.VariableTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ViewLoweringTest {
    private final Diagnostics diagnostics = mock(Diagnostics.class);
    private final AttributesLowering attributes = mock(AttributesLowering.class);
    
    { when(attributes.lower(any(), any())).thenReturn(ElementAttributes.EMPTY); }

    private static final String HEADER = """
            import ua.danyazero.obsession.api.Bound;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.component.ReactiveComponent;
            import ua.danyazero.obsession.api.component.StaticComponent;
            import ua.danyazero.obsession.api.view.ReactiveView;
            import ua.danyazero.obsession.api.view.StaticView;
            import ua.danyazero.obsession.api.view.Element;
            class Header implements StaticComponent {
                public StaticView render() { return null; }
            }
            class Button implements ReactiveComponent {
                Runnable onPress;
                Button(Runnable onPress) { this.onPress = onPress; }
                public ReactiveView render() { return null; }
            }
            class Panel implements StaticComponent {
                Element content;
                Panel(Element content) { this.content = content; }
                public StaticView render() { return null; }
            }
            class Card implements StaticComponent {
                String title;
                Card(String title, int unbound) { this.title = title; }
                public StaticView render() { return null; }
            }
            class Counter implements ReactiveComponent {
                @State int count;
                Counter(int start) { this.count = start; }
                public ReactiveView render() { return null; }
            }
            class TextField implements ReactiveComponent {
                @Bound String value;
                TextField(String value) { this.value = value; }
                public ReactiveView render() { return null; }
            }
            class Box<V> implements ReactiveComponent {
                @Bound V value;
                Box(V value) { this.value = value; }
                public ReactiveView render() { return null; }
            }
            """;

    private static final String DIV_IMPORT = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            """;

    private static final String DIV = DIV_IMPORT + """
            class T {
            """;

    @Test
    void stringChild_isUnsupported() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    String text = "hello";
                    Object x = f(text);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void nonStringChild_isUnsupported() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    int number = 1;
                    Object x = f(number);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void elementFactoryInvocation_becomesAnElementNode() throws Exception {
        var element = assertInstanceOf(ElementNode.class, lowerChild(DIV + """
                    Object x = f(div());
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("div", element.tag());
        assertEquals(TagKind.NORMAL, element.kind());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ternaryOfViews_becomesConditionExpression() throws Exception {
        var condition = assertInstanceOf(ConditionExpression.class, lowerChild(DIV + """
                    boolean flag = true;
                    Object x = f(flag ? div() : div());
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("div", assertInstanceOf(ElementNode.class, condition.left()).tag());
        assertEquals("div", assertInstanceOf(ElementNode.class, condition.right()).tag());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ternaryWithNullBranch_isAllowed() throws Exception {
        var condition = assertInstanceOf(ConditionExpression.class, lowerChild(DIV + """
                    boolean flag = true;
                    Object x = f(flag ? div() : null);
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("div", assertInstanceOf(ElementNode.class, condition.left()).tag());
        assertFalse(condition.right().isError());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void failedTernaryBranch_failsConditional() throws Exception {
        stubErrors();

        assertTrue(lowerChild(DIV + """
                    boolean flag = true;
                    Object x = f(flag ? div(helper()) : div());
                    static ua.danyazero.obsession.api.view.ReactiveChild helper() { return null; }
                    static Object f(Object... children) { return null; }
                }
                """).isError());

        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void newComponent_becomesAComponentNode() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    Object x = f(new Header());
                    static Object f(Object... children) { return null; }
                }
                """));
    
        assertEquals("Header", node.qualifiedName());
        assertTrue(node.arguments().isEmpty());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void constructorArgument_becomesAProp() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    Object x = f(new Card("hi", 1));
                    static Object f(Object... children) { return null; }
                }
                """));
    
        assertEquals(List.of(new Target.Prop("title")), node.arguments().getFirst().targets());
        assertEquals("hi", Concat.textOf((LiteralExpression) node.arguments().getFirst().value()));
        verifyNoInteractions(diagnostics);
    }

    @Test
    void stateSeedArgument_becomesASeed() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    Object x = f(new Counter(5));
                    static Object f(Object... children) { return null; }
                }
                """));
    
        assertEquals(List.of(new Target.StateSeed("count")), node.arguments().getFirst().targets());
    }

    @Test
    void argumentReadingState_makesTheNodeReactive() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    @State int total;
                    Object x = f(new Counter(total));
                    static Object f(Object... children) { return null; }
                }
                """));
    
        assertTrue(node.isReactive());
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "this.name"})
    void stateFieldGivenToABoundParameter_isItsPlace(String argument) throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    @State String name;
                    Object x = f(new TextField(%s));
                    static Object f(Object... children) { return null; }
                }
                """.formatted(argument)));

        var place = assertInstanceOf(VariableExpression.class, node.arguments().getFirst().value());
        assertEquals("name", place.name());
        assertEquals(VariableKind.STATE, place.kind());
        assertEquals(List.of(new Target.Bound("value")), node.arguments().getFirst().targets());
        assertTrue(node.isReactive());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void boundFieldGivenToABoundParameter_isPassedOn() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    @Bound String note;
                    Object x = f(new TextField(note));
                    static Object f(Object... children) { return null; }
                }
                """));

        var place = assertInstanceOf(VariableExpression.class, node.arguments().getFirst().value());
        assertEquals("note", place.name());
        assertEquals(VariableKind.BOUND, place.kind());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void placeOfAGenericChild_hasTheTypeOfItsArgument() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    @State String name;
                    Object x = f(new Box<>(name));
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals(List.of(new Target.Bound("value")), node.arguments().getFirst().targets());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"x\"", "name + \"!\"", "name.trim()", "label", "shared", "copy.name", "this.copy.name"})
    void argumentOfABoundParameterThatIsNotAPlace_isReported(String argument) throws Exception {
        stubErrors();

        var result = lowerChild(HEADER + """
                class T {
                    @State String name;
                    String label;
                    @State static String shared;
                    T copy;
                    Object x = f(new TextField(%s));
                    static Object f(Object... children) { return null; }
                }
                """.formatted(argument));

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_BOUND_ARGUMENT_UNSUPPORTED), any(), eq("value"), eq("TextField"));
    }

    @Test
    void placeOfAnotherType_isReported_evenWhereJavacAcceptsIt() throws Exception {
        stubErrors();

        var result = lowerChild(HEADER + """
                class T {
                    @State String name;
                    Object x = f(new Box<Object>(name));
                    static Object f(Object... children) { return null; }
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_BOUND_TYPE_MISMATCH),
                eq("name"), eq("java.lang.String"), eq("value"), eq("java.lang.Object"));
    }

    private static final String ROW = "import ua.danyazero.obsession.api.list.Ref;\n" + HEADER + """
            record Meta(String note) { }
            record Task(String title, Meta meta) {
                String label() { return title; }
            }
            class T {
                Ref<Task> task;
                T copy;
                T(Ref<Task> task) { this.task = task; }
                Object x = f(%s);
                static Object f(Object... children) { return null; }
            }
            """;

    @ParameterizedTest
    @ValueSource(strings = {"new TextField(task.get().title())", "new TextField(this.task.get().meta().note())", "new Box<>(task.get())"})
    void componentOfTheRowItem_isAPlace_throughTheRefOfTheRow(String child) throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(ROW.formatted(child), true));

        var place = assertInstanceOf(ItemPlace.class, node.arguments().getFirst().value());
        assertEquals(new VariableExpression("task", VariableKind.REACTIVE_PROP, place.ref().position()), place.ref());
        assertEquals(child.contains("meta") ? List.of("meta", "note") : child.contains("title") ? List.of("title") : List.of(), place.path());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {"new TextField(task.get().title().trim())", "new TextField(task.get().label())", "new Box<>(task.index())",
            "new TextField(copy.task.get().title())", "new TextField(task.get().title() + \"!\")"})
    void readOfTheRowItemThatIsNotAComponent_isNotAPlace(String child) throws Exception {
        stubErrors();

        var result = lowerChild(ROW.formatted(child), true);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_BOUND_ARGUMENT_UNSUPPORTED), any(), eq("value"), any());
    }

    @Test
    void componentOfTheRowItemOfAnotherType_isReported_withTheSourceOfThePlace() throws Exception {
        stubErrors();

        var result = lowerChild(ROW.formatted("new Box<Object>(task.get().title())"), true);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_BOUND_TYPE_MISMATCH),
                eq("task.get().title()"), eq("java.lang.String"), eq("value"), eq("java.lang.Object"));
    }

    @Test
    void componentOfTheRowItem_inAStaticComponent_isReported_becauseItsRefCanOnlyBeRead() throws Exception {
        stubErrors();

        var result = lowerChild(ROW.formatted("new TextField(task.get().title())"), false);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_REF_ACTION_STATIC), any(), eq("T"));
    }

    @Test
    void componentInTernary_isKept() throws Exception {
        var condition = assertInstanceOf(ConditionExpression.class, lowerChild(HEADER + """
                class T {
                    boolean flag = true;
                    Object x = f(flag ? new Header() : null);
                    static Object f(Object... children) { return null; }
                }
                """));
    
        assertInstanceOf(ComponentReference.class, condition.left());
    }

    @Test
    void newOfANonComponent_isReported() throws Exception {
        stubErrors();
    
        var result = lowerChild("""
                class T {
                    Object x = f(new Object());
                    static Object f(Object... children) { return null; }
                }
                """);
    
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_COMPONENT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void componentWithClassBody_isReported() throws Exception {
        stubErrors();
    
        var result = lowerChild(HEADER + """
                class T {
                    Object x = f(new Header() { });
                    static Object f(Object... children) { return null; }
                }
                """);
    
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_COMPONENT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void failedArgument_failsTheComponent() throws Exception {
        stubErrors();
    
        var result = lowerChild(HEADER + """
                class T {
                    Object x = f(new Card(System.getProperty("a"), 1));
                    static Object f(Object... children) { return null; }
                }
                """);
    
        assertTrue(result.isError());
    }

    @Test
    void callbackLambda_becomesAHandler() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    @State int done;
                    Object x = f(new Button(() -> done++));
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals(List.of(new Target.Prop("onPress")), node.arguments().getFirst().targets());
        var handler = assertInstanceOf(HandlerExpression.class, node.arguments().getFirst().value());
        assertTrue(handler.parameters().isEmpty());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void callbackMethodReference_becomesAHandler() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    @State int done;
                    void bump() { done++; }
                    Object x = f(new Button(this::bump));
                    static Object f(Object... children) { return null; }
                }
                """));
    
        assertInstanceOf(HandlerExpression.class, node.arguments().getFirst().value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void callbackPassedOn_staysAVariable() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    Runnable onPress;
                    Object x = f(new Button(onPress));
                    static Object f(Object... children) { return null; }
                }
                """));
    
        assertInstanceOf(VariableExpression.class, node.arguments().getFirst().value());
    }

    @Test
    void failedCallback_failsTheComponent() throws Exception {
        stubErrors();
    
        var result = lowerChild(HEADER + """
                class T {
                    Object x = f(new Button(() -> { while (true) { } }));
                    static Object f(Object... children) { return null; }
                }
                """);
    
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void elementField_becomesASlotNamedAfterTheField() throws Exception {
        var slot = assertInstanceOf(SlotExpression.class, lowerChild("""
                class T {
                    ua.danyazero.obsession.api.view.Element content;
                    T(ua.danyazero.obsession.api.view.Element content) { this.content = content; }
                    Object x = f(content);
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("content", slot.name());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void elementArgument_isLoweredAsAChildOfTheReference() throws Exception {
        var reference = assertInstanceOf(ComponentReference.class, lowerChild(DIV_IMPORT + HEADER + """
                class T {
                    Object x = f(new Panel(div()));
                    static Object f(Object... children) { return null; }
                }
                """));

        assertFalse(reference.arguments().isEmpty());
        var content = reference.arguments().getFirst();
        assertEquals(List.of(new Target.Prop("content")), content.targets());
        assertEquals("div", assertInstanceOf(ElementNode.class, content.value()).tag());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void staticElementField_isNotASlot() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    static ua.danyazero.obsession.api.view.Element header;
                    Object x = f(header);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertNotNull(result);
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void inheritedElementField_isNotASlot() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class Base { ua.danyazero.obsession.api.view.Element content; }
                class T extends Base {
                    Object x = f(content);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertNotNull(result);
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void elementFieldThatIsNotAConstructorParameter_isNotASlot() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    ua.danyazero.obsession.api.view.Element content;
                    Object x = f(content);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertNotNull(result);
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void slotShownTwice_isReportedAtTheSecondShow() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    ua.danyazero.obsession.api.view.Element content;
                    boolean flag;
                    T(ua.danyazero.obsession.api.view.Element content) { this.content = content; }
                    Object x = f(flag ? content : content);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertNotNull(result);
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_SLOT_REPEATED), eq("T"), eq("content"));
    }

    @Test
    void slotPassedStraightToAComponent_isReported() throws Exception {
        stubErrors();

        var result = lowerChild(HEADER + """
                class T {
                    ua.danyazero.obsession.api.view.Element content;
                    T(ua.danyazero.obsession.api.view.Element content) { this.content = content; }
                    Object x = f(new Panel(content));
                    static Object f(Object... children) { return null; }
                }
                """);

        assertNotNull(result);
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_SLOT_FORWARDED), eq("content"));
    }

    @Test
    void slotInsideAnElement_passedToAComponent_isNotForwarded() throws Exception {
        var reference = assertInstanceOf(ComponentReference.class, lowerChild(DIV_IMPORT + HEADER + """
                class T {
                    ua.danyazero.obsession.api.view.ReactiveChild content;
                    T(ua.danyazero.obsession.api.view.ReactiveChild content) { this.content = content; }
                    Object x = f(new Panel(div(content)));
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals(List.of(new Target.Prop("content")), reference.arguments().getFirst().targets());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void unboundArgument_isKeptInItsPlace_withTheTypeOfItsParameter() throws Exception {
        var node = assertInstanceOf(ComponentReference.class, lowerChild(HEADER + """
                class T {
                    Object x = f(new Card("hi", 1));
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals(List.of(TypeRef.declared("java.lang", "String"), new TypeRef.Primitive(PrimitiveKind.INT)), node.arguments().stream().map(Argument::type).toList());
        assertEquals(List.of(), node.arguments().get(1).targets());
        assertEquals(1, ((LiteralExpression) node.arguments().get(1).value()).value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void unboundArgumentThatIsNotAValue_isAnError() throws Exception {
        stubErrors();

        assertTrue(lowerChild(HEADER + """
                class T {
                    Object x = f(new Card("hi", java.util.Objects.hash(1, 2)));
                    static Object f(Object... children) { return null; }
                }
                """).isError());

        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }

    @Test
    void elementFactoryOutsideTheBuiltInElements_isReported() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    @ua.danyazero.obsession.api.elements.ElementFactory("textarea")
                    static ua.danyazero.obsession.api.view.ReactiveView textarea(Object... children) { return null; }

                    Object x = f(textarea());
                    static Object f(Object... children) { return null; }
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_ELEMENT_FACTORY_UNSUPPORTED), eq("textarea"), eq("T"));
    }

    @Test
    void elementFactoryOfTheHead_becomesAnElementNode() throws Exception {
        var element = assertInstanceOf(ElementNode.class, lowerChild("""
                import static ua.danyazero.obsession.api.elements.HeadElements.meta;
                class T {
                    Object x = f(meta(it -> it.name("description")));
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("meta", element.tag());
        assertEquals(TagKind.VOID, element.kind());
        verifyNoInteractions(diagnostics);
    }

    private Expression lowerChild(String source) throws Exception {
        return lowerChild(source, false);
    }

    private Expression lowerChild(String source, boolean reactive) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = new Scope(new Owner("T", reactive), fx.scopeOfDeclaration("x").path());

        if (scope.path().getLeaf() instanceof VariableTree variable
            && variable.getInitializer() instanceof MethodInvocationTree invocation) {

            return viewLowering(fx.javac).lower(invocation.getArguments().getFirst(), scope);
        }

        return null;
    }

    private ViewLowering viewLowering(Javac javac) {
        var literals = new LiteralLowering(javac, diagnostics);
        var values = new ValueLowering(javac, new VariableLowering(javac, literals, new Constructors(javac), diagnostics), literals, diagnostics);
        var constructors = new Constructors(javac);
        var variables = new VariableLowering(javac, literals, constructors, diagnostics);
        var statements = new StatementLowering(javac, values, diagnostics);
        var handlers = new HandlerLowering(javac, values, variables, statements, diagnostics);

        return new ViewLowering(javac, values, attributes, handlers, constructors, diagnostics);
    }
}
