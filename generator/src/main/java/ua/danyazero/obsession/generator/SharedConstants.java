package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.ExpressionMapper;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

public final class SharedConstants {

    private SharedConstants() { }

    public static List<SharedConstant> of(List<ComponentBlueprint> components) {
        return distinct(components.stream().flatMap(it -> it.constants().stream()).toList());
    }

    public static List<SharedConstant> of(Expression head) {
        var constants = new ArrayList<SharedConstant>();
        collect(head, constants);

        return distinct(constants);
    }

    private static Expression collect(Expression expression, List<SharedConstant> constants) {
        if (expression instanceof SharedConstant constant) constants.add(constant);

        return ExpressionMapper.map(expression, child -> collect(child, constants));
    }

    private static List<SharedConstant> distinct(List<SharedConstant> constants) {
        var byKey = new TreeMap<String, SharedConstant>();
        constants.forEach(it -> byKey.putIfAbsent(it.key(), it));

        return List.copyOf(byKey.values());
    }
}
