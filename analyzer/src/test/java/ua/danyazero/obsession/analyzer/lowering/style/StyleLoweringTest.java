package ua.danyazero.obsession.analyzer.lowering.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import com.sun.source.tree.LambdaExpressionTree;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;
import ua.danyazero.obsession.analyzer.lowering.LiteralLowering;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.analyzer.lowering.VariableLowering;
import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Key;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

class StyleLoweringTest {

    private static final String IMPORTS = "import ua.danyazero.obsession.api.style.*;\n";

    private static final String CARD = StyleRuleRegistry.group("T.CARD");
    private static final String VARIANT = "enum Variant { PRIMARY, SECONDARY, GHOST } Variant variant; ";

    private final Diagnostics diagnostics = Mockito.mock(Diagnostics.class);
    private final Declarations declarations = new Declarations();

    @Test
    void property_isDeclaredInPlainScope() throws Exception {
        lower("s.display(Display.FLEX)");

        assertEquals(Concat.string("flex"), valueOf("display"));
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void chain_isDeclaredInSourceOrder() throws Exception {
        lower("s.display(Display.FLEX).color(NamedColor.RED).zIndex(3)");

        assertEquals(List.of("display", "color", "z-index"),
            declarations.entries().keySet().stream().map(Key::property).toList());
    }

    @Test
    void factoryArgument_isFolded() throws Exception {
        lower("s.borderTopWidth(Css.px(2))");

        assertEquals(Concat.string("2px"), valueOf("border-top-width"));
    }

    @Test
    void nullArgument_isDeclaredAsNull() throws Exception {
        lower("s.color(null)");

        assertTrue(Concat.isNull(valueOf("color")));
    }

    @Test
    void shorthand_joinsArgumentsWithSpace() throws Exception {
        lower("s.borderWidth(Css.px(1), Css.px(2))");

        assertEquals(Concat.string("1px 2px"), valueOf("border-width"));
    }

    @Test
    void boxProperties_takeAuto_andTheRelativeUnits() throws Exception {
        lower("s.margin(Css.rem(1), Auto.AUTO).gap(Css.em(0.5), Css.vw(2)).maxHeight(Css.vh(80))");

        assertEquals(Concat.string("1rem auto"), valueOf("margin"));
        assertEquals(Concat.string("0.5em 2vw"), valueOf("gap"));
        assertEquals(Concat.string("80vh"), valueOf("max-height"));
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void flexProperties_takeTheirKeywords_andNumbers() throws Exception {
        lower("s.flexDirection(FlexDirection.ROW_REVERSE).justifyContent(JustifyContent.SPACE_BETWEEN).overflow(Overflow.HIDDEN, Overflow.AUTO).flexGrow(2)");

        assertEquals(Concat.string("row-reverse"), valueOf("flex-direction"));
        assertEquals(Concat.string("space-between"), valueOf("justify-content"));
        assertEquals(Concat.string("hidden auto"), valueOf("overflow"));
        assertEquals(2, assertInstanceOf(LiteralExpression.class, valueOf("flex-grow")).value());
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void textProperties_takeTheirKeywords_andLineHeightTakesANumberOrALength() throws Exception {
        lower("s.fontSize(Css.rem(1.25)).lineHeight(1.5).textAlign(TextAlign.CENTER).textDecoration(TextDecoration.LINE_THROUGH).whiteSpace(WhiteSpace.PRE_WRAP)");

        assertEquals(Concat.string("1.25rem"), valueOf("font-size"));
        assertEquals(1.5, assertInstanceOf(LiteralExpression.class, valueOf("line-height")).value());
        assertEquals(Concat.string("center"), valueOf("text-align"));
        assertEquals(Concat.string("line-through"), valueOf("text-decoration"));
        assertEquals(Concat.string("pre-wrap"), valueOf("white-space"));
        Mockito.verifyNoInteractions(diagnostics);

        lower("s.lineHeight(Css.px(20))");

        assertEquals(Concat.string("20px"), valueOf("line-height"));
    }

    @Test
    void visualProperties_takeTheirKeywords_andBorderRadiusClearsItsCorners() throws Exception {
        lower("s.borderTopLeftRadius(Css.px(8)).borderRadius(Css.px(4), Css.percent(50)).opacity(0.5).cursor(Cursor.NOT_ALLOWED).visibility(Visibility.HIDDEN)");

        assertTrue(Concat.isNull(valueOf("border-top-left-radius")));
        assertEquals(Concat.string("4px 50%"), valueOf("border-radius"));
        assertEquals(0.5, assertInstanceOf(LiteralExpression.class, valueOf("opacity")).value());
        assertEquals(Concat.string("not-allowed"), valueOf("cursor"));
        assertEquals(Concat.string("hidden"), valueOf("visibility"));
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void varargs_joinsArgumentsWithTheSeparatorOfTheProperty() throws Exception {
        lower("s.fontFamily(Css.family(\"A\"), Css.family(\"B\"))");

        assertEquals(Concat.string("\"A\", \"B\""), valueOf("font-family"));
    }

    @Test
    void shorthand_clearsItsEarlierLonghands() throws Exception {
        lower("s.borderTopWidth(Css.px(3)).borderWidth(Css.px(1))");

        assertTrue(Concat.isNull(valueOf("border-top-width")));
        assertEquals(Concat.string("1px"), valueOf("border-width"));
    }

    @Test
    void blockBody_isReported() throws Exception {
        lowerSource("Style x = s -> { s.display(Display.FLEX); };");

        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_NOT_A_CHAIN));
        assertTrue(declarations.entries().isEmpty());
    }

    @Test
    void methodWithoutDeclarationAnnotation_isReported() throws Exception {
        lowerSource("""
            interface Fn { void apply(Odd s); }
            class Odd extends StyleProperties<Odd> { public Odd plain() { return this; } }
            Fn x = s -> s.plain();
            """);
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_DECLARATION_UNSUPPORTED), Mockito.eq("plain"));
        assertTrue(declarations.entries().isEmpty());
    }

    @Test
    void custom_isDeclaredUnderItsName() throws Exception {
        lower("s.custom(\"--gap\", \"4px\")");
    
        var value = valueOf("--gap");
        assertTrue(value instanceof LiteralExpression);
        assertEquals("4px", Concat.textOf((LiteralExpression) value));
        Mockito.verifyNoInteractions(diagnostics);
    }
    
    @Test
    void custom_withInvalidName_isReported() throws Exception {
        lower("s.custom(\"gap;\", \"1\")");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_CUSTOM_PROPERTY_INVALID), Mockito.any());
        assertTrue(declarations.entries().isEmpty());
    }
    
    @Test
    void custom_withNullName_isReported() throws Exception {
        lower("s.custom(null, \"1\")");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_CUSTOM_PROPERTY_INVALID), Mockito.any());
    }
    
    @Test
    void custom_withForbiddenValue_isReported() throws Exception {
        lower("s.custom(\"--a\", \"x;y\")");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_VALUE_PATTERN_MISMATCH), Mockito.any(), Mockito.any());
        assertTrue(declarations.entries().isEmpty());
    }
    
    @Test
    void custom_withNullValue_isDeclaredAsNull() throws Exception {
        lower("s.custom(\"--a\", null)");
    
        assertTrue(Concat.isNull(valueOf("--a")));
    }

    @Test
    void pseudo_declaresInItsOwnScope() throws Exception {
        lower("s.color(NamedColor.RED).hover(h -> h.color(NamedColor.BLUE))");
    
        assertEquals(Concat.string("red"), valueOf(RuleScope.PLAIN, "color"));
        assertEquals(Concat.string("blue"), valueOf(new RuleScope.Pseudo(":hover", 70), "color"));
    }
    
    @Test
    void pseudo_insideAnotherPseudo_isReported() throws Exception {
        lower("s.hover(h -> h.focus(f -> f.color(NamedColor.RED)))");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_NESTED_SELECTOR), Mockito.any());
    }
    
    @Test
    void pseudo_withBlockBody_isReported() throws Exception {
        lower("s.hover(h -> { h.color(NamedColor.RED); })");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_NOT_A_CHAIN));
    }
    
    @Test
    void pseudo_withNonLambdaStyle_isReported() throws Exception {
        lowerSource("void m(Style given) { Style x = s -> s.hover(given); }");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_UNSUPPORTED), Mockito.any());
    }

    @Test
    void when_withOtherwise_choosesByCondition() throws Exception {
        lowerSource("boolean loading; Style x = s -> s.when(loading, a -> a.color(NamedColor.RED), b -> b.color(NamedColor.BLUE));");
    
        var condition = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        assertTrue(condition.left() instanceof LiteralExpression);
        assertEquals("red", Concat.textOf((LiteralExpression) condition.left()));
        assertTrue(condition.right() instanceof LiteralExpression);
        assertEquals("blue", Concat.textOf((LiteralExpression) condition.right()));
        Mockito.verifyNoInteractions(diagnostics);
    }
    
    @Test
    void when_withoutOtherwise_fallsBackToNull() throws Exception {
        lowerSource("boolean loading; Style x = s -> s.when(loading, a -> a.color(NamedColor.RED));");
    
        var condition = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        assertTrue(condition.left() instanceof LiteralExpression);
        assertEquals("red", Concat.textOf((LiteralExpression) condition.left()));
        assertTrue(Concat.isNull(condition.right()));
    }
    
    @Test
    void when_withoutOtherwise_fallsBackToEarlierValue() throws Exception {
        lowerSource("boolean loading; Style x = s -> s.color(NamedColor.BLUE).when(loading, a -> a.color(NamedColor.RED));");
    
        var condition = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        assertTrue(condition.right() instanceof LiteralExpression);
        assertEquals("blue", Concat.textOf((LiteralExpression) condition.right()));
    }
    
    @Test
    void when_withConstantCondition_choosesTheBranch() throws Exception {
        lower("s.when(true, a -> a.color(NamedColor.RED), b -> b.color(NamedColor.BLUE))");
    
        var value = valueOf("color");
        assertTrue(value instanceof LiteralExpression);
        assertEquals("red", Concat.textOf((LiteralExpression) value));
    }
    
    @Test
    void when_insidePseudo_keepsThePseudoScope() throws Exception {
        lowerSource("boolean loading; Style x = s -> s.hover(h -> h.when(loading, a -> a.color(NamedColor.RED)));");
    
        assertInstanceOf(ConditionExpression.class, valueOf(new RuleScope.Pseudo(":hover", 70), "color"));
        assertEquals(null, valueOf("color"));
    }
    
    @Test
    void when_withNonLambdaBranch_isReported() throws Exception {
        lowerSource("boolean loading; void m(Style given) { Style x = s -> s.when(loading, given); }");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_UNSUPPORTED), Mockito.any());
    }

    @Test
    void include_declaresEveryStyleInOrder() throws Exception {
        lower("s.include(a -> a.color(NamedColor.RED), b -> b.display(Display.FLEX))");
    
        assertEquals(List.of("color", "display"),
            declarations.entries().keySet().stream().map(Key::property).toList());
    }
    
    @Test
    void include_overridesEarlierDeclaration() throws Exception {
        lower("s.color(NamedColor.BLUE).include(a -> a.color(NamedColor.RED))");
    
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf("color")));
    }

    @Test
    void group_marksTheElement() throws Exception {
        lowerSource("static final Group CARD = new Group(); Style x = s -> s.group(CARD);");
    
        assertEquals(List.of(CARD), List.copyOf(declarations.markers()));
        Mockito.verifyNoInteractions(diagnostics);
    }
    
    @Test
    void groupState_declaresInTheGroupScope() throws Exception {
        lowerSource("static final Group CARD = new Group(); Style x = s -> s.groupHover(CARD, h -> h.color(NamedColor.RED));");
    
        var scope = new RuleScope.Grouped("." + CARD, ":hover", 70);
        assertTrue(declarations.markers().isEmpty());
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf(scope, "color")));
        assertEquals(null, valueOf("color"));
    }

    @Test
    void groupState_ofNonFieldValue_isReportedAndDeclaresNothing() throws Exception {
        lowerSource("Style x = s -> s.groupHover(new Group(), h -> h.color(NamedColor.RED));");

        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_GROUP_INVALID), Mockito.any());
        assertTrue(declarations.entries().isEmpty());
        assertTrue(declarations.markers().isEmpty());
    }

    @Test
    void groupState_ofInstanceField_isReportedAndDeclaresNothing() throws Exception {
        lowerSource("Group card = new Group(); Style x = s -> s.groupHover(card, h -> h.color(NamedColor.RED));");

        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_GROUP_INVALID), Mockito.any());
        assertTrue(declarations.entries().isEmpty());
        assertTrue(declarations.markers().isEmpty());
    }

    @Test
    void group_ofNonFieldValue_isReported() throws Exception {
        lowerSource("Style x = s -> s.group(new Group());");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_GROUP_INVALID), Mockito.any());
    }
    
    @Test
    void group_ofInstanceField_isReported() throws Exception {
        lowerSource("Group card = new Group(); Style x = s -> s.group(card);");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_GROUP_INVALID), Mockito.any());
    }
    
    @Test
    void group_insidePseudo_isReported() throws Exception {
        lowerSource("static final Group CARD = new Group(); Style x = s -> s.hover(h -> h.group(CARD));");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_GROUP_CONDITIONAL), Mockito.any());
    }
    
    @Test
    void group_insideWhen_isReported() throws Exception {
        lowerSource("boolean on; static final Group CARD = new Group(); Style x = s -> s.when(on, a -> a.group(CARD));");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_GROUP_CONDITIONAL), Mockito.any());
        assertTrue(declarations.markers().isEmpty());
    }
    
    @Test
    void groupState_insidePseudo_isReported() throws Exception {
        lowerSource("static final Group CARD = new Group(); Style x = s -> s.hover(h -> h.groupHover(CARD, g -> g.color(NamedColor.RED)));");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_NESTED_SELECTOR), Mockito.any());
    }

    @Test
    void match_chainsCasesInOrder() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> m"
            + ".on(Variant.PRIMARY, a -> a.color(NamedColor.RED))"
            + ".on(Variant.SECONDARY, b -> b.color(NamedColor.BLUE))"
            + ".otherwise(c -> c.color(NamedColor.GREEN)));");
    
        var first = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        assertTrue(first.left() instanceof LiteralExpression);
        assertEquals("red", Concat.textOf((LiteralExpression) first.left()));
        var second = assertInstanceOf(ConditionExpression.class, first.right());
        assertTrue(second.left() instanceof LiteralExpression);
        assertEquals("blue", Concat.textOf((LiteralExpression) second.left()));
        assertTrue(second.right() instanceof LiteralExpression);
        assertEquals("green", Concat.textOf((LiteralExpression) second.right()));
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void match_withoutOtherwise_fallsBackToNull() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> m.on(Variant.PRIMARY, a -> a.color(NamedColor.RED)));");
    
        var condition = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        assertTrue(Concat.isNull(condition.right()));
    }

    @Test
    void match_withSeveralConstants_joinsThemWithOr() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> m.on(Variant.PRIMARY, Variant.GHOST, a -> a.color(NamedColor.RED)));");
    
        var condition = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        var or = assertInstanceOf(BinaryExpression.class, condition.condition());
        assertEquals(BinaryOperator.OR, or.kind());
    }

    @Test
    void match_overConstant_choosesTheCase() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(Variant.SECONDARY, m -> m"
            + ".on(Variant.PRIMARY, a -> a.color(NamedColor.RED))"
            + ".on(Variant.SECONDARY, b -> b.color(NamedColor.BLUE))"
            + ".otherwise(c -> c.color(NamedColor.GREEN)));");
    
        var value = valueOf("color");
        assertTrue(value instanceof LiteralExpression);
        assertEquals("blue", Concat.textOf((LiteralExpression) value));
    }

    @Test
    void match_insidePseudo_keepsThePseudoScope() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.hover(h -> h.match(variant, m -> m.on(Variant.PRIMARY, a -> a.color(NamedColor.RED))));");
    
        assertInstanceOf(ConditionExpression.class, valueOf(new RuleScope.Pseudo(":hover", 70), "color"));
        assertEquals(null, valueOf("color"));
    }

    @Test
    void match_withDuplicateConstant_isReported() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> m"
            + ".on(Variant.PRIMARY, a -> a.color(NamedColor.RED))"
            + ".on(Variant.PRIMARY, b -> b.color(NamedColor.BLUE)));");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_MATCH_DUPLICATE_CASE), Mockito.any());
    }

    @Test
    void match_withCaseAfterOtherwise_isReported() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> m"
            + ".otherwise(a -> a.color(NamedColor.RED))"
            + ".on(Variant.PRIMARY, b -> b.color(NamedColor.BLUE)));");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_MATCH_OTHERWISE_MISPLACED), Mockito.any());
    }

    @Test
    void match_withTwoOtherwise_isReported() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> m"
            + ".otherwise(a -> a.color(NamedColor.RED))"
            + ".otherwise(b -> b.color(NamedColor.BLUE)));");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_MATCH_OTHERWISE_MISPLACED), Mockito.any());
    }

    @Test
    void match_withNonConstantCase_isReported() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> m.on(variant, a -> a.color(NamedColor.RED)));");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_MATCH_CONSTANT_INVALID), Mockito.any());
    }

    @Test
    void match_withNonLambdaCases_isReported() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, null);");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_MATCH_CASES_INVALID), Mockito.any());
    }

    @Test
    void match_withBlockCases_isReported() throws Exception {
        lowerSource(VARIANT + "Style x = s -> s.match(variant, m -> { m.on(Variant.PRIMARY, a -> a.color(NamedColor.RED)); });");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_MATCH_CASES_INVALID), Mockito.any());
    }

    @Test
    void nullStyle_declaresNothing() throws Exception {
        lower("s.include(null)");
    
        assertTrue(declarations.entries().isEmpty());
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void parenthesizedStyle_isUnwrapped() throws Exception {
        lower("s.include((a -> a.color(NamedColor.RED)))");
    
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf("color")));
    }

    @Test
    void ternaryStyle_choosesByCondition() throws Exception {
        lowerSource("boolean on; Style x = s -> s.include(on ? a -> a.color(NamedColor.RED) : b -> b.color(NamedColor.BLUE));");
    
        var condition = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        assertEquals("red", Concat.textOf((LiteralExpression) condition.left()));
        assertEquals("blue", Concat.textOf((LiteralExpression) condition.right()));
    }

    @Test
    void ternaryStyle_withNullBranch_fallsBackToEarlierValue() throws Exception {
        lowerSource("boolean on; Style x = s -> s.color(NamedColor.BLUE).include(on ? a -> a.color(NamedColor.RED) : null);");
    
        var condition = assertInstanceOf(ConditionExpression.class, valueOf("color"));
        assertEquals("red", Concat.textOf((LiteralExpression) condition.left()));
        assertEquals("blue", Concat.textOf((LiteralExpression) condition.right()));
    }

    @Test
    void ternaryStyle_withConstantCondition_choosesTheBranch() throws Exception {
        lower("s.include(true ? a -> a.color(NamedColor.RED) : b -> b.color(NamedColor.BLUE))");
    
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf("color")));
    }

    @Test
    void ternaryStyle_insidePseudo_keepsThePseudoScope() throws Exception {
        lowerSource("boolean on; Style x = s -> s.hover(h -> h.include(on ? a -> a.color(NamedColor.RED) : null));");
    
        assertInstanceOf(ConditionExpression.class, valueOf(new RuleScope.Pseudo(":hover", 70), "color"));
    }

    @Test
    void ownField_isExpanded() throws Exception {
        lowerSource("final Style card = a -> a.color(NamedColor.RED); Style x = s -> s.include(card);");
    
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf("color")));
        Mockito.verifyNoInteractions(diagnostics);
    }

    @Test
    void ownField_throughThis_isExpanded() throws Exception {
        lowerSource("final Style card = a -> a.color(NamedColor.RED); Style x = s -> s.include(this.card);");
    
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf("color")));
    }

    @Test
    void staticField_isExpanded() throws Exception {
        lowerSource("static final Style CARD = a -> a.color(NamedColor.RED); Style x = s -> s.include(T.CARD);");
    
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf("color")));
    }

    @Test
    void fieldStyle_keepsThePseudoScope() throws Exception {
        lowerSource("final Style card = a -> a.color(NamedColor.RED); Style x = s -> s.hover(card);");
    
        assertEquals("red", Concat.textOf((LiteralExpression) valueOf(new RuleScope.Pseudo(":hover", 70), "color")));
    }

    @Test
    void fieldStyle_insideTernary_isExpanded() throws Exception {
        lowerSource("boolean on; final Style card = a -> a.color(NamedColor.RED); Style x = s -> s.include(on ? card : null);");
    
        assertInstanceOf(ConditionExpression.class, valueOf("color"));
    }

    @Test
    void nonFinalField_isReported() throws Exception {
        lowerSource("Style card = a -> a.color(NamedColor.RED); Style x = s -> s.include(card);");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_FIELD_UNREACHABLE), Mockito.any());
        assertTrue(declarations.entries().isEmpty());
    }

    @Test
    void foreignInstanceField_isReported() throws Exception {
        lowerSource("final Style card = a -> a.color(NamedColor.RED); T other; Style x = s -> s.include(other.card);");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_FIELD_UNREACHABLE), Mockito.any());
    }

    @Test
    void fieldWithoutLambdaInitializer_isReported() throws Exception {
        lowerSource("final Style card = null; Style x = s -> s.include(card);");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_UNSUPPORTED), Mockito.any());
    }

    @Test
    void selfReferencingField_isReportedOnce() throws Exception {
        lowerSource("static final Style A = s -> s.include(T.A); Style x = s -> s.include(T.A);");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_RECURSIVE), Mockito.any());
    }

    @Test
    void cycleThroughWhen_isReported() throws Exception {
        lowerSource("static final Style A = s -> s.when(true, T.B); static final Style B = s -> s.include(T.A);"
            + " Style x = s -> s.include(T.A);");
    
        Mockito.verify(diagnostics).error(Mockito.any(), Mockito.eq(ErrorCode.STYLE_RECURSIVE), Mockito.any());
    }

    @Test
    void sameFieldTwice_isNotACycle() throws Exception {
        lowerSource("final Style card = a -> a.color(NamedColor.RED); Style x = s -> s.include(card).hover(card);");
    
        Mockito.verifyNoInteractions(diagnostics);
    }

    private Expression valueOf(String property) {
        return valueOf(RuleScope.PLAIN, property);
    }
    
    private Expression valueOf(RuleScope rule, String property) {
        return declarations.entries().get(new Key(rule, property));
    }

    private void lower(String chain) throws Exception {
        lowerSource("Style x = s -> " + chain + ";");
    }

    private void lowerSource(String field) throws Exception {
        var fx = JavacFixture.compile(IMPORTS + "class T { " + field + " }");
        var scope = fx.scopeOfInitializer("x");

        var literals = new LiteralLowering(fx.javac, diagnostics);
        var constructors = new Constructors(fx.javac);
        var value = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, constructors, diagnostics), literals, diagnostics);
        var styleLowering = new StyleLowering(fx.javac, value, new CssValueLowering(fx.javac, value, diagnostics), diagnostics);

        if (scope.path().getLeaf() instanceof LambdaExpressionTree tree) {
            styleLowering.lower(tree, scope, declarations);
        }
    }
}