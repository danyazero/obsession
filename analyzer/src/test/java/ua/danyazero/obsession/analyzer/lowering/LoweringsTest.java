package ua.danyazero.obsession.analyzer.lowering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.lang.model.element.TypeElement;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import com.sun.source.util.TreePath;

import ua.danyazero.obsession.analyzer.Lowerings;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.LetExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.expression.TextNode;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;
import java.util.Set;

class LoweringsTest {

    private static final String SOURCE = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.elements.StaticElements;
            import ua.danyazero.obsession.api.style.*;
            import ua.danyazero.obsession.api.view.*;
    
            class Row implements StaticComponent {
                String label;
                Row(String label) { this.label = label; }
                public StaticView render() { return StaticElements.p(Text.of(label)); }
            }
    
            class Page implements ReactiveComponent {
                @State int done;
                public ReactiveView render() {
                    return div(a -> a.style(s -> s.color(NamedColor.RED)).onClick(() -> done++),
                            new Row("first"),
                            Text.of(done));
                }
            }
            """;

    private final Diagnostics diagnostics = Mockito.mock(Diagnostics.class);
	
    @Test
    void component_isLoweredFromViewToRules() throws Exception {
        var fx = JavacFixture.compile(SOURCE);
        var blueprint = LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 1)));

        assertEquals("Page", blueprint.qualifiedName());
        assertEquals(1, blueprint.state().size());

        var div = assertInstanceOf(ElementNode.class, blueprint.view());
        assertEquals("div", div.tag());
        assertEquals(1, div.events().size());
        assertInstanceOf(HandlerExpression.class, div.events().getFirst().handler());
        assertEquals(AttributeKind.CLASS, div.attributes().getFirst().kind());

        assertEquals(1, blueprint.rules().size());
        assertEquals("color", blueprint.rules().getFirst().property());
        assertEquals("red", blueprint.rules().getFirst().value());

        var row = assertInstanceOf(ComponentReference.class, div.children().get(0));
        assertEquals("Row", row.qualifiedName());
        assertEquals(List.of(new Target.Prop("label")), row.arguments().getFirst().targets());
        assertInstanceOf(TextNode.class, div.children().get(1));
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void rules_belongToTheComponentThatDeclaredThem() throws Exception {
        var fx = JavacFixture.compile(SOURCE);
        var lowerings = new Lowerings(fx.javac, diagnostics);

        var page = LoweredUnits.componentOf(lowerings.components().lower(typeNamed(fx, 1)));
        var row = LoweredUnits.componentOf(lowerings.components().lower(typeNamed(fx, 0)));

        assertEquals(1, page.rules().size());
        assertTrue(row.rules().isEmpty());
    }

    @Test
    void readOfALocal_isADerivedRead_withTheTypeOfTheLocal_andAConstantIsPutInItsPlace() throws Exception {
        var fx = JavacFixture.compile("""
                import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
                import ua.danyazero.obsession.api.State;
                import ua.danyazero.obsession.api.Text;
                import ua.danyazero.obsession.api.component.*;
                import ua.danyazero.obsession.api.view.*;

                class Page implements ReactiveComponent {
                    @State int done;
                    public ReactiveView render() {
                        var title = "Done";
                        var next = done + 1;
                        final Integer twice = next * 2;
                        return div(Text.of(title), Text.of(twice));
                    }
                }
                """);

        var blueprint = LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 0)));

        var let = assertInstanceOf(LetExpression.class, blueprint.view());
        assertEquals(List.of("next", "twice"), let.bindings().stream().map(LocalBinding::name).toList());
        assertEquals(List.of(new TypeRef.Primitive(PrimitiveKind.INT), TypeRef.declared("java.lang", "Integer")), let.bindings().stream().map(LocalBinding::type).toList());
        assertEquals(Set.of("local:next"), let.bindings().get(1).value().reactiveRefs());
        var div = assertInstanceOf(ElementNode.class, let.body());
        var title = assertInstanceOf(TextNode.class, div.children().get(0));
        assertEquals(new LiteralExpression("Done", LiteralKind.STRING, title.value().position()), title.value());
        var twice = assertInstanceOf(TextNode.class, div.children().get(1));
        var read = assertInstanceOf(VariableExpression.class, twice.value());
        assertEquals("twice", read.name());
        assertEquals(VariableKind.DERIVED, read.kind());
        assertEquals(Set.of("state:done"), blueprint.view().reactiveRefs());
        Mockito.verifyNoInteractions(diagnostics);
    }

    private static TypeElement typeNamed(JavacFixture fx, int index) {
        var tree = fx.unit.getTypeDecls().get(index);

        return fx.javac.typeOf(TreePath.getPath(fx.unit, tree)).orElseThrow();
    }
}