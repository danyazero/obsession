package ua.danyazero.obsession.generator.css;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.CssRule;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.generator.GeneratorException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Stylesheet {

    private static final Comparator<CssRule> ORDER = Comparator
            .comparingInt((CssRule rule) -> rank(rule.scope()))
            .thenComparingInt(rule -> order(rule.scope()))
            .thenComparing(
                    Comparator.comparingInt(CssRule::coverage).reversed()
                            .thenComparing(CssRule::className)
            );

    private Stylesheet() { }

    public static String print(List<ComponentBlueprint> components) {
        var rules = new HashMap<String, Map.Entry<String, CssRule>>();
        for (var component : components) {
            for (var rule : component.rules()) {
                var entry = Map.entry(component.qualifiedName(), rule);
                var existing = rules.putIfAbsent(rule.className(), entry);
                if (existing != null && !existing.getValue().equals(rule)) {
                    throw new GeneratorException(
                            ErrorCode.GEN_CSS_CLASS_CONFLICT,
                            existing.getKey(), entry.getKey(), existing.getValue().className(),
                            text(existing.getValue()), text(entry.getValue())
                    );
                }
            }
        }

        var out = new StringBuilder();
        rules.values().stream()
                .map(Map.Entry::getValue)
                .sorted(ORDER)
                .forEach(it -> out.append(text(it)).append('\n'));

        return out.toString();
    }

    private static String text(CssRule rule) {
        return selector(rule) + "{" + rule.property() + ":" + rule.value() + "}";
    }

    private static String selector(CssRule rule) {
        var name = "." + rule.className();

        return switch (rule.scope()) {
            case RuleScope.Plain ignored ->  name;
            case RuleScope.Pseudo pseudo -> name + pseudo.selector();
            case RuleScope.Grouped grouped -> grouped.group() + grouped.state() + " " + name;
        };
    }

    private static int rank(RuleScope scope) {
        return switch (scope) {
            case RuleScope.Plain ignored -> 0;
            case RuleScope.Pseudo ignored -> 1;
            case RuleScope.Grouped ignored -> 2;
        };
    }

    private static int order(RuleScope scope) {
        return switch (scope) {
            case RuleScope.Plain ignored -> 0;
            case RuleScope.Pseudo pseudo -> pseudo.order();
            case RuleScope.Grouped grouped -> grouped.order();
        };
    }
}
