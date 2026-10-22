package ua.danyazero.obsession.analyzer.lowering.style;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import ua.danyazero.obsession.blueprint.CssRule;
import ua.danyazero.obsession.blueprint.RuleScope;

class StyleRuleRegistry {
    private static final String VARIABLE = "var(--)";
    private static final int FNV_32_INIT = 0x811c9dc5;
    private static final int FNV_32_PRIME = 0x01000193;

    private final Map<String, CssRule> byName = new HashMap<>();
    private final Map<String, Set<CssRule>> byOwner = new LinkedHashMap<>();

    CssRule mint(String owner, RuleScope scope, String property, String value, int coverage) {
        var key = keyOf(scope, property, value);
        
        return mint(owner, scope, property, key, ignored -> value, coverage);
    }

    CssRule mintVariable(String owner, RuleScope scope, String property, int coverage) {
        return mint(owner, scope, property, keyOf(scope, property, VARIABLE), name -> "var(--" + name + ")", coverage);
    }

    CssRule mint(String owner, RuleScope scope, String property, String key, Function<String, String> valueOf, int coverage) {

        for (int salt = 0; ; salt++) {
            var ruleName = "o" + Long.toString(hash(salt == 0 ? key : key + "+" + salt), 36);
            var rule = new CssRule(ruleName, scope, property, valueOf.apply(ruleName), coverage);
            var existing = byName.putIfAbsent(ruleName, rule);

            if (existing == null) {
                byOwner.computeIfAbsent(owner, ignored -> new LinkedHashSet<>())
                    .add(rule);

                return rule;
            }

            if (isSameDeclaration(existing, rule)) {
                byOwner.computeIfAbsent(owner, ignored -> new LinkedHashSet<>())
                    .add(existing);

                return existing;
            }
        }
    }

    List<CssRule> rulesOf(String owner) {
        return List.copyOf(byOwner.getOrDefault(owner, Set.<CssRule>of()));
    }

    static String keyOf(RuleScope scope, String property, String value) {
        return text(scope) + "|" + property + ":" + value;
    }

	private static String text(RuleScope scope) {
		return switch (scope) {
		    case RuleScope.Plain ignored -> "";
			case RuleScope.Pseudo pseudo -> pseudo.selector();
			case RuleScope.Grouped grouped -> grouped.group() + "|" + grouped.state();
		};
	}

	static long hash(String value) {
	    if (value == null) return 0;

		var hash = FNV_32_INIT;
        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            hash = (hash ^ (b & 0xff)) * FNV_32_PRIME;
        }

		return Integer.toUnsignedLong(hash);
	}

	private static boolean isSameDeclaration(CssRule a, CssRule b) {
	    return a.scope().equals(b.scope())
			&& a.property().equals(b.property())
			&& a.value().equals(b.value());
	}

	static String group(String field) {
		return "o" + Long.toString(hash("group|" + field), 36);
	}

}
