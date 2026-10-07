package ua.danyazero.obsession.analyzer;

import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;

import javax.lang.model.element.TypeElement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConstructorsTest {
    private static final String PRELUDE = """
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
        assertEquals(List.of(new ParameterBinding.Prop("label")), constructors.getFirst().parameters());
    }

    @Test
    void assignedParameter_ofStateField_bindsToStateSeed() throws Exception {
        var constructors = constructorsOf("""
                @State int count;
                T(int initial) { this.count = initial; }
                """);

        assertEquals(List.of(new ParameterBinding.StateSeed("count")), constructors.getFirst().parameters());
    }

    @Test
    void parameterUnderAnotherName_bindsToTheField() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String text) { this.label = text; }
                """);

        assertEquals(List.of(new ParameterBinding.Prop("label")), constructors.getFirst().parameters());
    }

    @Test
    void unassignedParameter_isServerOnly() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String label, int unused) { this.label = label; }
                """);

        assertEquals(
                List.of(new ParameterBinding.Prop("label"), ParameterBinding.SERVER_ONLY),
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

        assertEquals(List.of(ParameterBinding.SERVER_ONLY), constructors.getFirst().parameters());
    }

    @Test
    void assignmentWithoutThis_isNotABinding() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String text) { label = text; }
                """);

        assertEquals(List.of(ParameterBinding.SERVER_ONLY), constructors.getFirst().parameters());
    }

    @Test
    void staticField_isNotABindingTarget() throws Exception {
        var constructors = constructorsOf("""
                static String label;
                T(String text) { this.label = text; }
                """);

        assertEquals(List.of(ParameterBinding.SERVER_ONLY), constructors.getFirst().parameters());
    }

    @Test
    void delegation_inheritsTheBindingsOfTheTarget() throws Exception {
        var constructors = constructorsOf("""
                String label;
                int size;
                T(String label) { this(label, 0); }
                T(String label, int size) { this.label = label; this.size = size; }
                """);

        assertEquals(List.of(new ParameterBinding.Prop("label")), constructors.get(0).parameters());
        assertEquals(
                List.of(new ParameterBinding.Prop("label"), new ParameterBinding.Prop("size")),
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
                List.of(new ParameterBinding.Prop("label")),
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
                List.of(ParameterBinding.SERVER_ONLY, new ParameterBinding.Prop("second"), new ParameterBinding.Prop("first")),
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

        assertEquals(List.of(new ParameterBinding.Prop("size")), constructors.get(0).parameters());
    }

    @Test
    void delegation_withConflictingBindings_fallsBackToServerOnly() throws Exception {
        var constructors = constructorsOf("""
                String first;
                String second;
                T(String value) { this(value, value); }
                T(String first, String second) { this.first = first; this.second = second; }
                """);

        assertEquals(List.of(ParameterBinding.SERVER_ONLY), constructors.get(0).parameters());
    }

    @Test
    void delegation_toVarargs_isIgnored() throws Exception {
        var constructors = constructorsOf("""
                String[] labels;
                T(String label) { this(new String[] { label }); }
                T(String... labels) { this.labels = labels; }
                """);

        assertEquals(List.of(ParameterBinding.SERVER_ONLY), constructors.get(0).parameters());
    }

    @Test
    void ownAssignment_winsOverDelegation() throws Exception {
        var constructors = constructorsOf("""
                String label;
                String title;
                T(String value, int size) { this(value); this.title = value; }
                T(String label) { this.label = label; }
                """);

        assertEquals(
                List.of(new ParameterBinding.Prop("title"), ParameterBinding.SERVER_ONLY),
                constructors.get(0).parameters());
    }

    @Test
    void superCall_isNotADelegation() throws Exception {
        var constructors = constructorsOf("""
                String label;
                T(String label) { super(); this.label = label; }
                """);

        assertEquals(List.of(new ParameterBinding.Prop("label")), constructors.getFirst().parameters());
    }

    @Test
    void propsOf_listsOnlyPropBoundFields() throws Exception {
        var props = compile("""
                String label;
                @State int count;
                String internal;
                T(String label, int count) { this.label = label; this.count = count; }
                """).props();

        assertEquals(List.of(new PropField("label", "java.lang.String", false)), props);
    }

    @Test
    void propsOf_marksFunctionalInterfaceFieldsAsCallbacks() throws Exception {
        var props = compile("""
                Runnable onClick;
                String label;
                T(Runnable onClick, String label) { this.onClick = onClick; this.label = label; }
                """).props();

        assertEquals(
                List.of(new PropField("onClick", "java.lang.Runnable", true),
                        new PropField("label", "java.lang.String", false)),
                props);
    }

    @Test
    void propsOf_countsFieldsBoundByAnyConstructor() throws Exception {
        var props = compile("""
                String label;
                String title;
                T(String label) { this.label = label; }
                T(String title, int size) { this.title = title; }
                """).props();

        assertEquals(List.of("label", "title"), props.stream().map(PropField::name).toList());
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

        List<PropField> props() {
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
