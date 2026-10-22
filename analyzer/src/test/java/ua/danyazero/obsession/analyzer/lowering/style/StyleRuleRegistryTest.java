package ua.danyazero.obsession.analyzer.lowering.style;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.blueprint.CssRule;
import ua.danyazero.obsession.blueprint.RuleScope;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StyleRuleRegistryTest {

    private static final RuleScope HOVER = new RuleScope.Pseudo(":hover", 1);
    private static final RuleScope GROUP_HOVER = new RuleScope.Grouped("card", ":hover", 2);

    private final StyleRuleRegistry registry = new StyleRuleRegistry();

    @Test
    void mint_returnsRuleWithGivenFields() {
        var rule = registry.mint("Button", HOVER, "color", "red", 3);

        assertEquals(HOVER, rule.scope());
        assertEquals("color", rule.property());
        assertEquals("red", rule.value());
        assertEquals(3, rule.coverage());
    }

    @Test
    void mint_className_startsWithLetter() {
        var rule = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);

        assertTrue(rule.className().startsWith("o"));
    }

    @Test
    void mint_className_isDeterministicAcrossRegistries() {
        var first = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var second = new StyleRuleRegistry().mint("Other", RuleScope.PLAIN, "color", "red", 1);

        assertEquals(first.className(), second.className());
    }

    @Test
    void mint_sameDeclarationTwice_returnsEqualRule() {
        var first = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var second = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);

        assertEquals(first, second);
    }

    @Test
    void mint_sameDeclarationTwice_isListedOnceForOwner() {
        registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);

        assertEquals(1, registry.rulesOf("Button").size());
    }

    @Test
    void mint_sameDeclarationDifferentCoverage_isNotACollision() {
        var first = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var second = registry.mint("Button", RuleScope.PLAIN, "color", "red", 2);

        assertEquals(first.className(), second.className());
    }

    @Test
    void mint_differentValue_givesDifferentClassName() {
        var red = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var blue = registry.mint("Button", RuleScope.PLAIN, "color", "blue", 1);

        assertNotEquals(red.className(), blue.className());
    }

    @Test
    void mint_differentProperty_givesDifferentClassName() {
        var color = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var background = registry.mint("Button", RuleScope.PLAIN, "background", "red", 1);

        assertNotEquals(color.className(), background.className());
    }

    @Test
    void mint_sameDeclarationInDifferentScopes_givesDifferentClassNames() {
        var plain = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var hover = registry.mint("Button", HOVER, "color", "red", 1);
        var grouped = registry.mint("Button", GROUP_HOVER, "color", "red", 1);

        assertEquals(3, List.of(plain.className(), hover.className(), grouped.className()).stream().distinct().count());
    }

    @Test
    void mint_sameDeclarationForDifferentOwners_shareClassName() {
        var button = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var link = registry.mint("Link", RuleScope.PLAIN, "color", "red", 1);

        assertEquals(button.className(), link.className());
    }

    @Test 
    void rulesOf_sharedDeclaration_isListedForEveryOwner() {
        var button = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var link = registry.mint("Link", RuleScope.PLAIN, "color", "red", 1);

        assertEquals(List.of(button), registry.rulesOf("Button"));
        assertEquals(List.of(link), registry.rulesOf("Link"));
    }

    @Test void rulesOf_sharedDeclaration_keepsOwnerMintOrder() {
        registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var margin = registry.mint("Button", RuleScope.PLAIN, "margin", "0", 1);
        
        var color = registry.mint("Link", RuleScope.PLAIN, "color", "red", 1);
        registry.mint("Link", RuleScope.PLAIN, "margin", "0", 1);
        
        assertEquals(List.of(color, margin), registry.rulesOf("Link"));
    }

    @Test
    void rulesOf_sharedDeclarationMintedTwice_isListedOnceForSecondOwner() {
        registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        registry.mint("Link", RuleScope.PLAIN, "color", "red", 1);
        registry.mint("Link", RuleScope.PLAIN, "color", "red", 1);
    
        assertEquals(1, registry.rulesOf("Link").size());
    }
    
    @Test
    void rulesOf_collidingDeclarationFromAnotherOwner_getsItsOwnRule() {
        var first = registry.mint("Button", RuleScope.PLAIN, "color", COLLIDING_A, 1);
        var second = registry.mint("Link", RuleScope.PLAIN, "color", COLLIDING_B, 1);
    
        assertEquals(List.of(first), registry.rulesOf("Button"));
        assertEquals(List.of(second), registry.rulesOf("Link"));
    }

    private static final String COLLIDING_A = "339ff";
    private static final String COLLIDING_B = "78880";

    @Test
    void collidingPair_stillCollidesUnderCurrentKeyFormat() {
        assertEquals(
            StyleRuleRegistry.hash(StyleRuleRegistry.keyOf(RuleScope.PLAIN, "color", COLLIDING_A)),
            StyleRuleRegistry.hash(StyleRuleRegistry.keyOf(RuleScope.PLAIN, "color", COLLIDING_B)));
    }

    @Test
    void mint_hashCollision_probesForAFreeClassName() {
        var first = registry.mint("Button", RuleScope.PLAIN, "color", COLLIDING_A, 1);
        var second = registry.mint("Button", RuleScope.PLAIN, "color", COLLIDING_B, 1);

        assertNotEquals(first.className(), second.className());
        assertEquals(List.of(first, second), registry.rulesOf("Button"));
    }

    @Test
    void mint_hashCollision_isResolvedTheSameWayOnRepeat() {
        registry.mint("Button", RuleScope.PLAIN, "color", COLLIDING_A, 1);
        var second = registry.mint("Button", RuleScope.PLAIN, "color", COLLIDING_B, 1);

        assertEquals(second, registry.mint("Button", RuleScope.PLAIN, "color", COLLIDING_B, 1));
    }

    @Test
    void mint_groupedScope_separatesGroupFromState() {
        var first = registry.mint("Button", new RuleScope.Grouped("a", "bc", 1), "color", "red", 1);
        var second = registry.mint("Button", new RuleScope.Grouped("ab", "c", 1), "color", "red", 1);

        assertNotEquals(first.className(), second.className());
    }

    @Test
    void mintVariable_valueReferencesOwnClassName() {
        var rule = registry.mintVariable("Button", RuleScope.PLAIN, "margin", 1);
    
        assertEquals("var(--" + rule.className() + ")", rule.value());
    }
    
    @Test
    void mintVariable_sameDeclarationTwice_returnsEqualRule() {
        var first = registry.mintVariable("Button", RuleScope.PLAIN, "margin", 1);
        var second = registry.mintVariable("Link", RuleScope.PLAIN, "margin", 1);
    
        assertEquals(first, second);
    }
    
    @Test
    void mintVariable_differsFromConstantOfSameProperty() {
        var constant = registry.mint("Button", RuleScope.PLAIN, "margin", "0", 1);
        var variable = registry.mintVariable("Button", RuleScope.PLAIN, "margin", 1);
    
        assertNotEquals(constant.className(), variable.className());
    }
    
    @Test
    void mintVariable_differentScope_givesDifferentClassName() {
        var plain = registry.mintVariable("Button", RuleScope.PLAIN, "margin", 1);
        var hover = registry.mintVariable("Button", HOVER, "margin", 1);
    
        assertNotEquals(plain.className(), hover.className());
    }

    @Test
    void rulesOf_unknownOwner_returnsEmptyList() {
        assertEquals(List.of(), registry.rulesOf("Missing"));
    }

    @Test
    void rulesOf_keepsMintOrder() {
        var color = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var margin = registry.mint("Button", RuleScope.PLAIN, "margin", "0", 1);
        var hover = registry.mint("Button", HOVER, "color", "blue", 1);

        assertEquals(List.of(color, margin, hover), registry.rulesOf("Button"));
    }

    @Test
    void rulesOf_separatesOwners() {
        var button = registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var link = registry.mint("Link", RuleScope.PLAIN, "color", "blue", 1);

        assertEquals(List.of(button), registry.rulesOf("Button"));
        assertEquals(List.of(link), registry.rulesOf("Link"));
    }

    @Test
    void rulesOf_returnsUnmodifiableSnapshot() {
        registry.mint("Button", RuleScope.PLAIN, "color", "red", 1);
        var snapshot = registry.rulesOf("Button");

        registry.mint("Button", RuleScope.PLAIN, "margin", "0", 1);

        assertEquals(1, snapshot.size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(
            new CssRule("x", RuleScope.PLAIN, "p", "v", 0)));
    }

    @Test
    void group_isStableAndDistinctPerField() {
        assertEquals(StyleRuleRegistry.group("A.CARD"), StyleRuleRegistry.group("A.CARD"));
        assertNotEquals(StyleRuleRegistry.group("A.CARD"), StyleRuleRegistry.group("A.ROW"));
        assertTrue(StyleRuleRegistry.group("A.CARD").startsWith("o"));
    }
    
}
