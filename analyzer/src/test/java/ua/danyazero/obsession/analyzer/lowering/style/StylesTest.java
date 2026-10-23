package ua.danyazero.obsession.analyzer.lowering.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.ElementAttributes;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;
import ua.danyazero.obsession.analyzer.lowering.LiteralLowering;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.analyzer.lowering.VariableLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;

class StylesTest {

    private static final String SOURCE = """
           import ua.danyazero.obsession.api.style.*;
           class T {
               Style red = s -> s.color(NamedColor.RED);
               Style blue = s -> s.color(NamedColor.BLUE);
           }
           """;
           
    private final Diagnostics diagnostics = Mockito.mock(Diagnostics.class);
	
    @Test
    void session_turnsStylesIntoClassesAndRules() throws Exception {
        var fx = JavacFixture.compile(SOURCE);
        var styles = styles(fx);
        var session = styles.session();
        var scope = fx.scopeOfInitializer("red");

        session.include(scope.path().getLeaf(), scope);
        var result = session.apply(ElementAttributes.EMPTY, "T");

        var rule = styles.rulesOf("T").getFirst();
        assertEquals(1, styles.rulesOf("T").size());
        assertEquals("color", rule.property());
        assertEquals("red", rule.value());
        assertEquals(Concat.string(rule.className()), result.attributes().getFirst().value());
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void sessions_shareRulesOfTheSameOwner() throws Exception {
        var fx = JavacFixture.compile(SOURCE);
        var styles = styles(fx);

        for (var field : new String[] { "red", "red", "blue" }) {
            var session = styles.session();
            var scope = fx.scopeOfInitializer(field);
            session.include(scope.path().getLeaf(), scope);
            session.apply(ElementAttributes.EMPTY, "T");
        }

        assertEquals(2, styles.rulesOf("T").size());
        assertTrue(styles.rulesOf("Other").isEmpty());
    }

    @Test
    void session_withoutStyles_leavesAttributesUntouched() throws Exception {
        var styles = styles(JavacFixture.compile(SOURCE));

        assertSame(ElementAttributes.EMPTY, styles.session().apply(ElementAttributes.EMPTY, "T"));
    }
    
    private Styles styles(JavacFixture fx) {
        var literals = new LiteralLowering(fx.javac, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);

        return new Styles(fx.javac, new ValueLowering(fx.javac, variables, literals, diagnostics), diagnostics);
    }
}