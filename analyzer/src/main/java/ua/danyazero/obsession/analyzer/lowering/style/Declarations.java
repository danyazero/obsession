package ua.danyazero.obsession.analyzer.lowering.style;

import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.expression.Expression;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.SequencedSet;


final class Declarations {

    private final Declarations parent;
    private final Map<String, Integer> coverage;
    private final SequencedMap<Key, Expression> values = new LinkedHashMap<>();
    private final SequencedSet<String> markers = new LinkedHashSet<>();

    Declarations() {
        this(null, new HashMap<>());
    }

    private Declarations(Declarations parent, Map<String, Integer> coverage) {
        this.parent = parent;
        this.coverage = coverage;
    }

    Declarations branch() {
        return new Declarations(this, coverage);
    }

    void set(Key key, Expression value, List<String> longhands) {
        coverage.put(key.property(), longhands.size());
        for (var longhand : longhands) {
            var overridden = new Key(key.scope(), longhand);
            if (declares(overridden)) values.put(overridden, Concat.NULL);
        }
        values.put(key, value);
    }

    void mergeConditional(Expression condition, Declarations whenTrue, Declarations whenFalse) {
        mergeCases(List.of(new Case(condition, whenTrue)), whenFalse);
    }

    void mergeCases(List<Case> cases, Declarations otherwise) {
        for (var key : mergedKeys(cases, otherwise)) {
            values.put(key, merged(key, cases, otherwise));
        }
    }

    void mark(String className) {
        markers.add(className);
    }

    SequencedSet<String> markers() {
        return Collections.unmodifiableSequencedSet(markers);
    }

    SequencedMap<Key, Expression> entries() {
        return Collections.unmodifiableSequencedMap(values);
    }

    int coverageOf(String property) {
        return coverage.getOrDefault(property, 0);
    }

    boolean isRoot() {
        return parent == null;
    }

    boolean hasGroups() {
        return !markers.isEmpty()
               || values.keySet().stream().anyMatch(key -> key.scope() instanceof RuleScope.Grouped);
    }

    boolean declares(Key key) {
        return values.containsKey(key) || parent != null && parent.declares(key);
    }

    private static SequencedSet<Key> mergedKeys(List<Case> cases, Declarations otherwise) {
        var keys = new LinkedHashSet<Key>();
        for (var matched : cases) {
            keys.addAll(matched.declarations().values.keySet());
        }
        keys.addAll(otherwise.values.keySet());

        return keys;
    }

    private Expression merged(Key key, List<Case> cases, Declarations otherwise) {
        var previous = current(key);
        var value = otherwise.values.getOrDefault(key, previous);
        for (var matched : cases.reversed()) {
            var branch = matched.declarations().values.getOrDefault(key, previous);
            value = branch.equals(value) ? value : ConstantConditions.choose(matched.condition(), branch, value);
        }

        return value;
    }

    private Expression current(Key key) {
        if (values.containsKey(key)) return values.get(key);

        return parent == null ? Concat.NULL : parent.current(key);
    }

    record Key(RuleScope scope, String property) { }

    record Case(Expression condition, Declarations declarations) { }

}