package ua.danyazero.obsession.blueprint;

public record ComponentUnit(
    ComponentBlueprint blueprint
) implements Unit {

	@Override
	public String qualifiedName() {
		return blueprint.qualifiedName();
	} 
    
}