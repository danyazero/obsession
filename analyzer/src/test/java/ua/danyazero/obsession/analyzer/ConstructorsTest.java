package ua.danyazero.obsession.analyzer;

import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ParameterBinding;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;
import ua.danyazero.obsession.blueprint.ConstructorBinding;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.TypeElement;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConstructorsTest {
    private static final String PRELUDE = """
            import ua.danyazero.obsession.api.Bound;
            import ua.danyazero.obsession.api.State;
            import java.util.function.Consumer;

            class T {
            """;

    @Test
    void assignedParameter_bindsToProp() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String label) { this.label = label; }
                """);

        assertEquals(1, constructors.size());
        assertEquals(List.of(ParameterBinding.of(new Target.Prop("label"))), constructors.getFirst().parameters());
    }

    @Test
    void assignedParameter_ofStateField_bindsToStateSeed() throws Exception {
        var constructors = constructorsOf("""
                @State int count;
                T(int initial) { this.count = initial; }
                """);

        assertEquals(List.of(ParameterBinding.of(new Target.StateSeed("count"))), constructors.getFirst().parameters());
    }

    @Test
    void assignedParameter_ofBoundField_bindsToThePlace_andTheFieldIsNotAProp() throws Exception {
        var compiled = compile("""
                @Bound String value;
                T(String value) { this.value = value; }
                """);

        assertEquals(List.of(ParameterBinding.of(new Target.Bound("value"))), compiled.bindings().getFirst().parameters());
        assertEquals(Map.of(), compiled.props());
    }

    @Test
    void parameterUnderAnotherName_bindsToTheField() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String text) { this.label = text; }
                """);

        assertEquals(List.of(ParameterBinding.of(new Target.Prop("label"))), constructors.getFirst().parameters());
    }

    @Test
    void unassignedParameter_isServerOnly() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String label, int unused) { this.label = label; }
                """);

        assertEquals(
                List.of(ParameterBinding.of(new Target.Prop("label")), ParameterBinding.UNBOUND),
                constructors.getFirst().parameters());
    }

    @Test
    void parameterTypes_areErased_andFormTheSignature() throws Exception {
        var constructors = constructorsOf("""
                java.util.List<String> items;
                T(java.util.List<String> items, int size) { this.items = items; }
                """);

        var binding = constructors.getFirst();
        assertEquals(List.of("java.util.List", "int"), binding.parameterTypes());
        assertEquals("java.util.List,int", binding.signature());
    }

    @Test
    void assignmentFromExpression_isNotABinding() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String label) { this.label = label.trim(); }
                """);

        assertEquals(List.of(ParameterBinding.UNBOUND), constructors.getFirst().parameters());
    }

    @Test
    void assignmentWithoutThis_isNotABinding() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String text) { label = text; }
                """);

        assertEquals(List.of(ParameterBinding.UNBOUND), constructors.getFirst().parameters());
    }

    @Test
    void staticField_isNotABindingTarget() throws Exception {
        var constructors = constructorsOf("""
                static String label;
                T(String text) { this.label = text; }
                """);

        assertEquals(List.of(ParameterBinding.UNBOUND), constructors.getFirst().parameters());
    }

    @Test
    void delegation_inheritsTheBindingsOfTheTarget() throws Exception {
        var constructors = constructorsOf("""
                String label;
                int size;
                T(String label) { this(label, 0); }
                T(String label, int size) { this.label = label; this.size = size; }
                """);

        assertEquals(List.of(ParameterBinding.of(new Target.Prop("label"))), constructors.get(0).parameters());
        assertEquals(
                List.of(ParameterBinding.of(new Target.Prop("label")), ParameterBinding.of(new Target.Prop("size"))),
                constructors.get(1).parameters());
    }

    @Test
    void delegation_followsChainsOfConstructors() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T() { this("x"); }
                T(String text) { this(text, 1); }
                T(String label, int size) { this.label = label; }
                """);

        assertEquals(List.of(), constructors.get(0).parameters());
        assertEquals(
                List.of(ParameterBinding.of(new Target.Prop("label"))),
                constructors.get(1).parameters());
    }

    @Test
    void delegation_mapsArgumentsByPosition() throws Exception {
        var constructors = constructorsOf("""
                String first;
                String second;
                T(int ignored, String a, String b) { this(b, a); }
                T(String first, String second) { this.first = first; this.second = second; }
                """);

        assertEquals(
                List.of(ParameterBinding.UNBOUND,
                        ParameterBinding.of(new Target.Prop("second")),
                        ParameterBinding.of(new Target.Prop("first"))),
                constructors.get(0).parameters());
    }

    @Test
    void delegation_withLiteralArgument_leavesTheLiteralUnbound() throws Exception {
        var constructors = constructorsOf("""
                String label;
                int size;
                T(int size) { this("fixed", size); }
                T(String label, int size) { this.label = label; this.size = size; }
                """);

        assertEquals(List.of(ParameterBinding.of(new Target.Prop("size"))), constructors.get(0).parameters());
    }

    @Test
    void delegation_passingOneParameterTwice_fillsBothSlots() throws Exception {
        var constructors = constructorsOf("""
                String first;
                String second;
                T(String value) { this(value, value); }
                T(String first, String second) { this.first = first; this.second = second; }
                """);

        assertEquals(
                List.of(ParameterBinding.of(new Target.Prop("first"), new Target.Prop("second"))),
                constructors.get(0).parameters());
    }

    @Test
    void delegation_toVarargs_isIgnored() throws Exception {
        var constructors = constructorsOf("""
                String[] labels;
                T(String label) { this(new String[] { label }); }
                T(String... labels) { this.labels = labels; }
                """);

        assertEquals(List.of(ParameterBinding.UNBOUND), constructors.get(0).parameters());
    }

    @Test
    void ownAssignment_addsToDelegation() throws Exception {
        var constructors = constructorsOf("""
                String label;
                String title;
                T(String value, int size) { this(value); this.title = value; }
                T(String label) { this.label = label; }
                """);

        assertEquals(
                List.of(ParameterBinding.of(new Target.Prop("label"), new Target.Prop("title")), ParameterBinding.UNBOUND),
                constructors.get(0).parameters());
    }

    @Test
    void ownAssignment_overridesADelegatedSlotOfTheSameField() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String value, int size) { this(value); this.label = "fixed"; }
                T(String label) { this.label = label; }
                """);

        assertEquals(
                List.of(ParameterBinding.UNBOUND, ParameterBinding.UNBOUND),
                constructors.get(0).parameters());
    }

    @Test
    void oneParameter_fillsEveryFieldItIsAssignedTo() throws Exception {
        var constructors = constructorsOf("""
                String label;
                String title;
                T(String value) { this.label = value; this.title = value; }
                """);

        assertEquals(
                List.of(ParameterBinding.of(new Target.Prop("label"), new Target.Prop("title"))),
                constructors.getFirst().parameters());
    }

    @Test
    void oneParameter_fillsAPropAndAStateSeedAtOnce() throws Exception {
        var constructors = constructorsOf("""
                String label;
                @State String draft;
                T(String value) { this.label = value; this.draft = value; }
                """);

        assertEquals(
                List.of(ParameterBinding.of(new Target.Prop("label"), new Target.StateSeed("draft"))),
                constructors.getFirst().parameters());
    }

    @Test
    void fieldAssignedTwice_belongsToTheLastParameter() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String text, String other) { this.label = text; this.label = other; }
                """);

        assertEquals(
                List.of(ParameterBinding.UNBOUND, ParameterBinding.of(new Target.Prop("label"))),
                constructors.getFirst().parameters());
    }

    @Test
    void fieldOverwrittenByANonParameter_isNotBound() throws Exception {
        var compiled = compile("""
                String label;
                T(String value) { this.label = value; this.label = "fixed"; }
                """);

        assertEquals(List.of(ParameterBinding.UNBOUND), compiled.bindings().getFirst().parameters());
        assertTrue(compiled.props().isEmpty());
    }

    @Test
    void propsOf_listsEveryFieldOneParameterFills() throws Exception {
        var props = compile("""
                String label;
                String title;
                T(String value) { this.label = value; this.title = value; }
                """).props();

        assertEquals(List.of("label", "title"), List.copyOf(props.keySet()));
    }

    @Test
    void superCall_isNotADelegation() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String label) { super(); this.label = label; }
                """);

        assertEquals(List.of(ParameterBinding.of(new Target.Prop("label"))), constructors.getFirst().parameters());
    }

    @Test
    void propsOf_listsOnlyPropBoundFields() throws Exception {
        var props = compile("""
                String label;
                @State int count;
                String internal;
                T(String label, int count) { this.label = label; this.count = count; }
                """).props();

        assertEquals(Map.of("label", new PropField("label", TypeRef.declared("java.lang", "String"), false, null)), props);
    }

    @Test
    void propsOf_marksFunctionalInterfaceFieldsAsCallbacks() throws Exception {
        var props = compile("""
                Runnable onClick;
                String label;
                T(Runnable onClick, String label) { this.onClick = onClick; this.label = label; }
                """).props();

        assertEquals(List.of("onClick", "label"), List.copyOf(props.keySet()));
        assertEquals(new PropField("onClick", TypeRef.declared("java.lang", "Runnable"), true, null), props.get("onClick"));
        assertEquals(new PropField("label", TypeRef.declared("java.lang", "String"), false, null), props.get("label"));
    }

    @Test
    void propsOf_countsFieldsBoundByAnyConstructor() throws Exception {
        var props = compile("""
                String label;
                String title;
                T(String label) { this.label = label; }
                T(String title, int size) { this.title = title; }
                """).props();

        assertEquals(List.of("label", "title"), List.copyOf(props.keySet()));
    }

    @Test
    void propOf_looksUpASingleField() throws Exception {
        var compiled = compile("""
                String label;
                String internal;
                T(String label) { this.label = label; }
                """);

        assertEquals(new PropField("label", TypeRef.declared("java.lang", "String"), false, null),
                compiled.constructors().propOf(compiled.owner(), "label").orElseThrow());
        assertTrue(compiled.constructors().propOf(compiled.owner(), "internal").isEmpty());
    }

    @Test
    void propOf_marksCallbackField() throws Exception {
        var compiled = compile("""
                Runnable onClick;
                T(Runnable onClick) { this.onClick = onClick; }
                """);

        assertEquals(new PropField("onClick", TypeRef.declared("java.lang", "Runnable"), true, null),
                compiled.constructors().propOf(compiled.owner(), "onClick").orElseThrow());
    }

    @Test
    void propOf_handlerField_isCallback() throws Exception {
        var compiled = compile("""
                ua.danyazero.obsession.api.action.Handler onClick;
                T(ua.danyazero.obsession.api.action.Handler onClick) { this.onClick = onClick; }
                """);

        assertTrue(compiled.constructors().propOf(compiled.owner(), "onClick").orElseThrow().isCallback());
    }

    @Test
    void propOf_handlerImplementation_isCallback() throws Exception {
        var compiled = compile("""
                interface Click extends ua.danyazero.obsession.api.action.Handler { }
                Click onClick;
                T(Click onClick) { this.onClick = onClick; }
                """);

        assertTrue(compiled.constructors().propOf(compiled.owner(), "onClick").orElseThrow().isCallback());
    }

    @Test
    void propOf_cssValueField_isNotCallback() throws Exception {
        var compiled = compile("""
                ua.danyazero.obsession.api.style.CssValue color;
                T(ua.danyazero.obsession.api.style.CssValue color) { this.color = color; }
                """);

        assertFalse(compiled.constructors().propOf(compiled.owner(), "color").orElseThrow().isCallback());
    }

    @Test
    void propOf_cssValueAlsoHandler_isNotCallback() throws Exception {
        var compiled = compile("""
                interface Both extends ua.danyazero.obsession.api.action.Handler,
                        ua.danyazero.obsession.api.style.CssValue { }
                Both value;
                T(Both value) { this.value = value; }
                """);

        assertFalse(compiled.constructors().propOf(compiled.owner(), "value").orElseThrow().isCallback());
    }

    @Test
    void propOf_stateField_isEmpty() throws Exception {
        var compiled = compile("""
                @State int count;
                T(int initial) { this.count = initial; }
                """);

        assertTrue(compiled.constructors().propOf(compiled.owner(), "count").isEmpty());
    }

    @Test
    void propOf_unknownField_isEmpty() throws Exception {
        var compiled = compile("""
                String label;
                T(String label) { this.label = label; }
                """);

        assertTrue(compiled.constructors().propOf(compiled.owner(), "missing").isEmpty());
    }

    @Test
    void propOf_fieldBoundByAnyConstructor_isFound() throws Exception {
        var compiled = compile("""
                String label;
                String title;
                T(String label) { this.label = label; }
                T(String title, int size) { this.title = title; }
                """);

        assertTrue(compiled.constructors().propOf(compiled.owner(), "title").isPresent());
    }

    @Test
    void propOf_matchesPropsOf() throws Exception {
        var compiled = compile("""
                String label;
                T(String label) { this.label = label; }
                """);

        assertSame(compiled.props().get("label"),
                compiled.constructors().propOf(compiled.owner(), "label").orElseThrow());
    }

    @Test
    void implicitConstructor_hasNoParameters() throws Exception {
        var constructors = constructorsOf("String label;");

        assertEquals(1, constructors.size());
        assertTrue(constructors.getFirst().parameters().isEmpty());
    }

    private record Compiled(Constructors constructors, TypeElement owner) {
        List<ConstructorBinding> bindings() {
            return constructors.of(owner);
        }

        Map<String, PropField> props() {
            return constructors.propsOf(owner);
        }
    }

    private static List<ConstructorBinding> constructorsOf(String members) throws Exception {
        return compile(members).bindings();
    }

    private static Compiled compile(String members) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + members + "\n}\n");
        var type = fx.unit.getTypeDecls().getFirst();
        var owner = fx.javac.typeOf(TreePath.getPath(fx.unit, type)).orElseThrow();

        return new Compiled(new Constructors(fx.javac), owner);
    }
}
