package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;

final class Blueprints {

    private Blueprints() { }

    static Position at(int line) {
        return new Position(line, 1);
    }

    static ComponentReference ref(String name, int line) {
        return new ComponentReference(name, List.of(), List.of(), at(line));
    }

    static ElementNode div(Expression... children) {
        return new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), List.of(children), at(1));
    }

    static ComponentUnit component(String name, Expression... children) {
        return withView(name, div(children));
    }

    static ComponentUnit withView(String name, Expression view) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentUnit(new ComponentBlueprint(name, simple, simple + ".java",
                false, List.of(), List.of(), List.of(), view));
    }

    static Source source(Unit... units) {
        var source = new Source();
        for (var unit : units) source.found.put(unit.qualifiedName(), unit);

        return source;
    }

}
