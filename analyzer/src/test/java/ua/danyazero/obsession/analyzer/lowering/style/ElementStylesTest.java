package ua.danyazero.obsession.analyzer.lowering.style;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.ElementAttributes;
import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Key;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElementStylesTest {

    private static final RuleScope HOVER = new RuleScope.Pseudo(":hover", 1);

    private static final Key COLOR = new Key(RuleScope.PLAIN, "color");
    private static final Key MARGIN = new Key(RuleScope.PLAIN, "margin");
    private static final Key HOVER_COLOR = new Key(HOVER, "color");

    private static final Expression LOADING = new VariableExpression("loading", VariableKind.STATE, Position.NONE);
    private static final Expression WIDTH = new VariableExpression("width", VariableKind.STATE, Position.NONE);

    private final StyleRuleRegistry registry = new StyleRuleRegistry();
    private final ElementStyles styles = new ElementStyles(registry);
    private final Declarations declarations = new Declarations();

    @Test
    void apply_noDeclarations_leavesAttributesUntouched() {
        var attributes = new ElementAttributes(List.of(classAttribute("card")), List.of(), List.of(), null);

        assertEquals(attributes, apply(attributes));
    }

    @Test
    void apply_constant_addsMintedClass() {
        declarations.set(COLOR, literal("red"), List.of());

        var result = apply(ElementAttributes.EMPTY);

        assertEquals(List.of(classAttribute(classOf("Button", COLOR, "red"))), result.attributes());
        assertTrue(result.styles().isEmpty());
    }

    @Test
    void apply_constants_joinClassesInDeclarationOrder() {
        declarations.set(COLOR, literal("red"), List.of());
        declarations.set(MARGIN, literal("0"), List.of());

        var result = apply(ElementAttributes.EMPTY);

        assertEquals(List.of(classAttribute(
            classOf("Button", COLOR, "red") + " " + classOf("Button", MARGIN, "0"))), result.attributes());
    }

    @Test
    void apply_pseudoConstant_mintsRuleInItsScope() {
        declarations.set(HOVER_COLOR, literal("blue"), List.of());

        apply(ElementAttributes.EMPTY);

        assertEquals(HOVER, registry.rulesOf("Button").getFirst().scope());
    }

    @Test
    void apply_nullValue_addsNoClass() {
        declarations.set(COLOR, Concat.NULL, List.of());

        assertEquals(ElementAttributes.EMPTY, apply(ElementAttributes.EMPTY));
        assertEquals(List.of(), registry.rulesOf("Button"));
    }

    @Test
    void apply_marker_comesBeforeDeclaredClasses() {
        declarations.mark("oGroup");
        declarations.set(COLOR, literal("red"), List.of());

        var result = apply(ElementAttributes.EMPTY);

        assertEquals(List.of(classAttribute("oGroup " + classOf("Button", COLOR, "red"))), result.attributes());
    }

    @Test
    void apply_existingClass_isKeptBeforeStyleClasses() {
        declarations.set(COLOR, literal("red"), List.of());
        var attributes = new ElementAttributes(List.of(classAttribute("card")), List.of(), List.of(), null);

        var result = apply(attributes);

        assertEquals(List.of(classAttribute("card " + classOf("Button", COLOR, "red"))), result.attributes());
    }

    @Test
    void apply_existingClass_staysInItsPosition() {
        declarations.set(COLOR, literal("red"), List.of());
        var id = new Attribute("id", "id", literal("a"), AttributeKind.VALUE, Position.NONE);
        var title = new Attribute("title", "title", literal("b"), AttributeKind.VALUE, Position.NONE);
        var attributes = new ElementAttributes(List.of(id, classAttribute("card"), title), List.of(), List.of(), null);

        var result = apply(attributes);

        assertEquals(id, result.attributes().get(0));
        assertEquals(title, result.attributes().get(2));
    }

    @Test
    void apply_attributeOfClassKind_isMergedWhateverItIsNamed() {
        declarations.set(COLOR, literal("red"), List.of());
        var classes = new Attribute("klass", "klass", literal("card"), AttributeKind.CLASS, Position.NONE);
        var attributes = new ElementAttributes(List.of(classes), List.of(), List.of(), null);

        var result = apply(attributes).attributes();

        assertEquals(1, result.size());
        assertEquals(AttributeKind.CLASS, result.getFirst().kind());
        assertEquals(literal("card " + classOf("Button", COLOR, "red")), result.getFirst().value());
    }

    @Test
    void apply_attributeNamedClassOfOtherKind_isNotMerged() {
        declarations.set(COLOR, literal("red"), List.of());
        var plain = new Attribute("class", "className", literal("card"), AttributeKind.VALUE, Position.NONE);
        var attributes = new ElementAttributes(List.of(plain), List.of(), List.of(), null);

        var result = apply(attributes).attributes();

        assertEquals(List.of(plain, classAttribute(classOf("Button", COLOR, "red"))), result);
    }

    @Test
    void apply_dynamicValue_mintsVariableClassAndStyleVariable() {
        declarations.set(MARGIN, WIDTH, List.of());

        var result = apply(ElementAttributes.EMPTY);

        var rule = registry.rulesOf("Button").getFirst();
        assertEquals("var(--" + rule.className() + ")", rule.value());
        assertEquals(List.of(classAttribute(rule.className())), result.attributes());
        assertEquals(List.of(new StyleVariable("--" + rule.className(), WIDTH)), result.styles());
    }

    @Test
    void apply_dynamicValue_keepsStyleVariablesAlreadyOnTheElement() {
        declarations.set(MARGIN, WIDTH, List.of());
        var existing = new StyleVariable("--oOther", LOADING);
        var attributes = new ElementAttributes(List.of(), List.of(), List.of(existing), null);

        var result = apply(attributes);

        assertEquals(existing, result.styles().getFirst());
        assertEquals(2, result.styles().size());
    }

    @Test
    void apply_conditionOverConstants_togglesClasses() {
        declarations.set(COLOR, new ConditionExpression(LOADING, literal("gray"), literal("red"), Position.NONE), List.of());

        var result = apply(ElementAttributes.EMPTY);

        assertEquals(List.of(classAttribute(new ConditionExpression(LOADING,
            literal(classOf("Button", COLOR, "gray")),
            literal(classOf("Button", COLOR, "red")), Position.NONE))), result.attributes());
        assertTrue(result.styles().isEmpty());
    }

    @Test
    void apply_conditionWithNullBranch_togglesAgainstEmptyString() {
        declarations.set(COLOR, new ConditionExpression(LOADING, literal("gray"), Concat.NULL, Position.NONE), List.of());

        var result = apply(ElementAttributes.EMPTY);

        assertEquals(List.of(classAttribute(new ConditionExpression(LOADING,
            literal(classOf("Button", COLOR, "gray")),
            literal(""), Position.NONE))), result.attributes());
    }

    @Test
    void apply_conditionAfterFixedClasses_isSeparatedBySpace() {
        declarations.set(MARGIN, literal("0"), List.of());
        declarations.set(COLOR, new ConditionExpression(LOADING, literal("gray"), Concat.NULL, Position.NONE), List.of());

        var result = apply(ElementAttributes.EMPTY);

        var margin = classOf("Button", MARGIN, "0");
        var gray = classOf("Button", COLOR, "gray");
        assertEquals(List.of(classAttribute(Concat.join(
            literal(margin),
            new ConditionExpression(LOADING, literal(" " + gray), literal(""), Position.NONE)))), result.attributes());
    }

    @Test
    void apply_conditionWithDynamicBranch_fallsBackToVariable() {
        declarations.set(MARGIN, new ConditionExpression(LOADING, WIDTH, literal("0"), Position.NONE), List.of());

        var result = apply(ElementAttributes.EMPTY);

        assertEquals(1, result.styles().size());
        assertEquals(1, registry.rulesOf("Button").size());
        assertTrue(registry.rulesOf("Button").getFirst().value().startsWith("var(--"));
    }

    @Test
    void apply_usesCoverageOfTheProperty() {
        declarations.set(new Key(RuleScope.PLAIN, "border"), literal("1px"), List.of("border-width", "border-style"));

        apply(ElementAttributes.EMPTY);

        assertEquals(2, registry.rulesOf("Button").getFirst().coverage());
    }

    @Test
    void apply_sameDeclarationInTwoOwners_sharesClassName() {
        declarations.set(COLOR, literal("red"), List.of());

        var button = styles.apply(ElementAttributes.EMPTY, declarations, "Button");
        var link = styles.apply(ElementAttributes.EMPTY, declarations, "Link");

        assertEquals(button, link);
        assertEquals(registry.rulesOf("Button"), registry.rulesOf("Link"));
    }

    private ElementAttributes apply(ElementAttributes attributes) {
        return styles.apply(attributes, declarations, "Button");
    }

    private String classOf(String owner, Key key, String value) {
        return registry.mint(owner, key.scope(), key.property(), value, 0).className();
    }

    private static Attribute classAttribute(String value) {
        return classAttribute(literal(value));
    }

    private static Attribute classAttribute(Expression value) {
        return new Attribute("class", "className", value, AttributeKind.CLASS, Position.NONE);
    }

    private static Expression literal(String value) {
        return Concat.string(value);
    }
}