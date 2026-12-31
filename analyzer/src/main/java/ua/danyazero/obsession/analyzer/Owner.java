package ua.danyazero.obsession.analyzer;

import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import javax.lang.model.element.VariableElement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class Owner {
    private final String qualifiedName;
    private final boolean isReactive;
    private final Map<String, Integer> shownSlots = new HashMap<>();
    private final Map<VariableElement, Expression> constants = new HashMap<>();
    private final Set<VariableElement> derived = new HashSet<>();
    private final Map<String, Action> actions = new LinkedHashMap<>();
    private final Set<String> usedFields = new HashSet<>();
    private final Map<String, SharedConstant> sharedConstants = new LinkedHashMap<>();
    private final Set<JsExport> functions = new LinkedHashSet<>();
    private final Set<String> mountedWidgets = new HashSet<>();
    private int synthetics;

    public Owner(String qualifiedName, boolean isReactive) {
        this.qualifiedName = qualifiedName;
        this.isReactive = isReactive;
    }

    public int showSlot(String name) {
        return shownSlots.merge(name, 1, Integer::sum);
    }

    public void useField(String name) {
        usedFields.add(name);
    }

    public boolean usesField(String name) {
        return usedFields.contains(name);
    }

    public SharedConstant useConstant(SharedConstant constant) {
        sharedConstants.putIfAbsent(constant.key(), constant);

        return constant;
    }

    public List<SharedConstant> sharedConstants() {
        return List.copyOf(sharedConstants.values());
    }

    public JsExport useFunction(JsExport function) {
        functions.add(function);

        return function;
    }

    public boolean mountWidget(String name) {
        return mountedWidgets.add(name);
    }

    public boolean mountsWidget(String name) {
        return mountedWidgets.contains(name);
    }

    public List<JsExport> functions() {
        return List.copyOf(functions);
    }

    public void declareConstant(VariableElement local, Expression value) {
        constants.put(local, value);
    }

    public void declareDerived(VariableElement local) {
        derived.add(local);
    }

    public Optional<Expression> readOf(VariableElement local, Position at) {
        if (derived.contains(local)) {
            return Optional.of(new VariableExpression(local.getSimpleName().toString(), VariableKind.DERIVED, at));
        }

        return Optional.ofNullable(constants.get(local));
    }

    public void addAction(Action action) {
        var known = actions.putIfAbsent(action.name(), action);
        if (known != null && !known.content().equals(action.content())) {
            throw new IllegalStateException("The actions at " + known.position() + " and " + action.position()
                    + " of " + qualifiedName + " are different, but both have the name " + action.name());
        }
    }

    public List<Action> actions() {
        return List.copyOf(actions.values());
    }

    public String nextSyntheticName() {
        return "s$" + synthetics++;
    }

    public String getQualifiedName() {
        return qualifiedName;
    }

    public boolean showsSlot(String name) {
        return shownSlots.containsKey(name);
    }

    public boolean isReactive() {
        return isReactive;
    }

}
