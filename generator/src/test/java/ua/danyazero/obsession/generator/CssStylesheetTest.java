package ua.danyazero.obsession.generator;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.CssRule;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.generator.css.Stylesheet;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CssStylesheetTest {

    private static final RuleScope HOVER = new RuleScope.Pseudo(":hover", 70);
    private static final RuleScope FOCUS = new RuleScope.Pseudo(":focus", 50);
    private static final RuleScope CARD_HOVER = new RuleScope.Grouped(".ocard", ":hover", 70);

    @Test
    void rules_areOrderedByScope_thenByTheOrderOfTheScope_thenByCoverage_thenByName() {
        var printed = Stylesheet.print(List.of(component("app.Home",
                new CssRule("oc", CARD_HOVER, "color", "red", 0),
                new CssRule("ob", HOVER, "color", "blue", 0),
                new CssRule("oa", FOCUS, "color", "green", 0),
                new CssRule("oz", RuleScope.PLAIN, "margin-top", "0", 0),
                new CssRule("oy", RuleScope.PLAIN, "margin", "1px", 4),
                new CssRule("ox", RuleScope.PLAIN, "color", "red", 0))));

        assertEquals("""
                .oy{margin:1px}
                .ox{color:red}
                .oz{margin-top:0}
                .oa:focus{color:green}
                .ob:hover{color:blue}
                .ocard:hover .oc{color:red}
                """, printed);
    }

    @Test
    void rule_ofTwoComponents_isWrittenOneTime() {
        var rule = new CssRule("oa", RuleScope.PLAIN, "color", "red", 0);

        var printed = Stylesheet.print(List.of(component("app.Home", rule), component("app.Badge", rule)));

        assertEquals(".oa{color:red}\n", printed);
    }

    @Test
    void componentsWithoutRules_giveAnEmptyStylesheet() {
        assertEquals("", Stylesheet.print(List.of(component("app.Home"))));
    }

    @Test
    void twoRulesWithOneClassName_areAConflict() {
        var red = new CssRule("oa", RuleScope.PLAIN, "color", "red", 0);
        var blue = new CssRule("oa", HOVER, "color", "blue", 0);

        var error = assertThrows(GeneratorException.class,
                () -> Stylesheet.print(List.of(component("app.Home", red), component("lib.Badge", blue))));

        assertEquals(ErrorCode.GEN_CSS_CLASS_CONFLICT, error.problem().code());
        assertEquals(List.of("app.Home", "lib.Badge", "oa", ".oa{color:red}", ".oa:hover{color:blue}"), error.problem().args());
    }

    private static ComponentBlueprint component(String name, CssRule... rules) {
        return new ComponentBlueprint(name, name.substring(name.lastIndexOf('.') + 1), name + ".java", false, null, null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(rules), List.of(), List.of(), List.of(), null);
    }
}
