package ua.danyazero.obsession.analyzer.lowering.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;
import ua.danyazero.obsession.analyzer.lowering.LiteralLowering;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.analyzer.lowering.VariableLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.style.Keyword;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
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

    @Test
    void factory_withIntArgument_isFoldedIntoOneLiteral() throws Exception {
        assertEquals("8px", cssOf("Length", "Css.px(8)"));
    }
    
    @Test
    void factory_withDoubleArgument_keepsJavaTextOfTheNumber() throws Exception {
        assertEquals("1.5px", cssOf("Length", "Css.px(1.5)"));
    }
    
    @Test
    void factory_withSeveralArguments_fillsEveryPlaceholder() throws Exception {
        assertEquals("rgb(1, 2, 3)", cssOf("Color", "Css.rgb(1, 2, 3)"));
    }
    
    @Test
    void factory_withPercentTemplate_appendsTheSuffix() throws Exception {
        assertEquals("50%", cssOf("Length", "Css.percent(50)"));
    }
    
    @Test
    void factory_withNestedFactory_isFolded() throws Exception {
        var result = lower(IMPORTS + """
            class T {
                @CssFormat("calc({0} + {1})") static Length calc(Length a, Length b) { return null; }
                Length x = calc(Css.px(1), Css.percent(2));
            }
            """);
    
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals("calc(1px + 2%)", literal.value());
    }
    
    @Test
    void factory_withoutArguments_isItsFormat() throws Exception {
        var result = lower(IMPORTS + """
            class T {
                @CssFormat("inherit") static CssWide inherit() { return CssWide.INHERIT; }
                CssWide x = inherit();
            }
            """);
    
        assertEquals("inherit", assertInstanceOf(LiteralExpression.class, result).value());
    }
    
    @Test
    void factory_withKeywordArgument_usesItsCss() throws Exception {
        var result = lower(IMPORTS + """
            class T {
                @CssFormat("cubic({0})") static Length wrap(FontWeight w) { return null; }
                Length x = wrap(FontWeight.SEMI_BOLD);
            }
            """);
    
        assertEquals("cubic(600)", assertInstanceOf(LiteralExpression.class, result).value());
    }
    
    @Test
    void factory_withDynamicArgument_isNotFolded() throws Exception {
        var result = lower(IMPORTS + """
            class T {
                int width = 3;
                Length x = Css.px(width);
            }
            """);
    
        assertInstanceOf(BinaryExpression.class, result);
    }
    
    @Test
    void call_withoutCssFormat_isReportedAsUnsupported() throws Exception {
        lower("""
            class T {
                static int plain() { return 1; }
                int x = plain();
            }
            """);
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.VALUE_UNSUPPORTED), Mockito.any());
    }

    @Test
    void hex_withValidColor_isFolded() throws Exception {
        assertEquals("#ff0000", cssOf("Color", "Css.hex(\"#ff0000\")"));
    }
    
    @Test
    void hex_withInvalidColor_isReported() throws Exception {
        lower(IMPORTS + "class T { Color x = Css.hex(\"#ff00zz\"); }");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_VALUE_PATTERN_MISMATCH), Mockito.any(), Mockito.any());
    }
    
    @Test
    void family_withForbiddenCharacter_isReported() throws Exception {
        lower(IMPORTS + "class T { FontFamily x = Css.family(\"a;b\"); }");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_VALUE_PATTERN_MISMATCH), Mockito.any(), Mockito.any());
    }
    
    @Test
    void family_withValidName_isFolded() throws Exception {
        assertEquals("\"Roboto\"", cssOf("FontFamily", "Css.family(\"Roboto\")"));
    }
    
    @Test
    void hex_withDynamicArgument_isNotChecked() throws Exception {
        lower(IMPORTS + """
            class T {
                String c = "#zz";
                Color x = Css.hex(c);
            }
            """);
    
        verifyNoInteractions(diagnostics);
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