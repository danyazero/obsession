package ua.danyazero.obsession.blueprint;

import java.util.List;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;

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
    List<SharedConstant> constants,
    List<JsExport> functions,
    List<String> widgets,
    Expression view
) {

    public boolean isPage() {
        return page != null;
    }
}