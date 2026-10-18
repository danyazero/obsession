package ua.danyazero.obsession.blueprint.expression;

import java.util.List;

import ua.danyazero.obsession.blueprint.CssRule;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.StateField;

public record ComponentBlueprint(
    String qualifiedName,
    String simpleName,
    String sourceFile,
    boolean isReactive,
    List<StateField> state,
    List<PropField> props,
    List<CssRule> rules,
    Expression view
) {
}