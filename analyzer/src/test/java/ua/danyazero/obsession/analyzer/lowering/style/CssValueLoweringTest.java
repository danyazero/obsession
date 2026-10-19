package ua.danyazero.obsession.analyzer.lowering.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;
import ua.danyazero.obsession.analyzer.lowering.LiteralLowering;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.analyzer.lowering.VariableLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.style.Keyword;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

public class CssValueLoweringTest {

    private static final String IMPORTS = "import ua.danyazero.obsession.api.style.*;\n";
    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test 
    void number_isDelegatedToValueLowering() throws Exception {
        var literal = literalOf("class T { int x = 8; }");

        assertEquals(LiteralKind.INT, literal.kind());
        assertEquals(8, literal.value());
        verifyNoInteractions(diagnostics);
    }

    @Test 
    void string_isDelegatedToValueLowering() throws Exception {
        var literal = literalOf("class T { String x = \"red\"; }");

        assertEquals(LiteralKind.STRING, literal.kind());
        assertEquals("red", literal.value());
    }

    @Test 
    void keyword_userKebabCaseOfTheConstantName() throws Exception {
        assertEquals("normal", cssOf("FontWeight", "FontWeight.NORMAL"));
        assertEquals("inherit", cssOf("FontWeight", "FontWeight.INHERIT"));
    }

    @Test
    void keyword_withUnerscore_becomesKebabCAse() throws Exception {
        assertEquals("flex-start", cssOf("AlignItems", "AlignItems.FLEX_START"));
    }

    @Test
    void keyword_withCssKeyword_usesTheAnnotationValue() throws Exception {
        assertEquals("600", cssOf("FontWeight", "FontWeight.SEMI_BOLD"));
        assertEquals("300", cssOf("FontWeight", "FontWeight.LIGHT"));
        assertEquals(":root", cssOf("Selector", "Selector.ROOT"));
    }

    @Test
    void keyword_isAStringLiteral() throws Exception {
        var literal = literalOf(IMPORTS + "class T { FontWeight x = FontWeight.BOLD; }");

        assertEquals(LiteralKind.STRING, literal.kind());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void enumConstantOfOtherEnum_isDelegatedToValueLowering() throws Exception {
        var result = lower("""
            enum Status { LOADING }
            class T { Status x = Status.LOADING; }
            """);

        var constant = assertInstanceOf(EnumConstantExpression.class, result);
        assertEquals("LOADING", constant.constant());
    }

    @Test
    void staticFinalField_isNotTreatedAsKeyword() throws Exception {
        var result = lower(IMPORTS + """
            class T {
                static final FontWeight W = FontWeight.BOLD;
                FontWeight x = W;
            }
            """);

        assertEquals(false, result instanceof LiteralExpression);
    }

    @Test
    void everyApiKeywordConstant_matchesItsCss() throws Exception {
        for (var type : List.of("FontWeight", "Selector", "AlignItems", "NamedColor")) {
            var enumType = Class.forName("ua.danyazero.obsession.api.style." + type);
            for (var constant : enumType.getEnumConstants()) {
                var name = ((Enum<?>) constant).name();

                assertEquals(((Keyword) constant).css(), cssOf(type, type + "." + name), type + "." + name);
            }
        }
    }

    private String cssOf(String type, String expression) throws Exception {
        var literal = literalOf(IMPORTS + "class T { " + type + " x = " + expression + "; }");

        if (literal.value() instanceof String value) return value;
        return null;
    }

	private LiteralExpression literalOf(String source) throws Exception {
		return assertInstanceOf(LiteralExpression.class, lower(source));
	}

	private Expression lower(String source) throws Exception {
    	var fx = JavacFixture.compile(source);
    	var scope =  fx.scopeOfInitializer("x");
		return cssValueLowering(fx.javac).lower(scope.path().getLeaf(), scope);
	}

	private CssValueLowering cssValueLowering(Javac javac) {
    	var literals = new LiteralLowering(javac, diagnostics);
    	var constructors = new Constructors(javac);
    	var values = new ValueLowering(javac, new VariableLowering(javac, literals, constructors, diagnostics), literals, diagnostics);
	
		return new CssValueLowering(javac, values, diagnostics);
	}
	
}