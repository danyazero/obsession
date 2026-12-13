package ua.danyazero.obsession.blueprint;

public record HeadUnit(
    HeadBlueprint blueprint
) implements Unit {

    @Override
    public String qualifiedName() {
        return blueprint.qualifiedName();
    }
}
