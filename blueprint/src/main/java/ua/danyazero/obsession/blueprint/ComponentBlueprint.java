package ua.danyazero.obsession.blueprint;

import java.util.List;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record ComponentBlueprint(
    String qualifiedName,
    String simpleName,
    String sourceFile,
    boolean isReactive,
    PageConfig page,
    Expression head,
    List<StateField> state,
    List<PropField> props,
    List<ConstructorBinding> constructors,
    List<Loader> loaders,
    List<QueryField> queries,
    List<CssRule> rules,
    Expression view
) {

    public boolean isPage() {
        return page != null;
    }
}