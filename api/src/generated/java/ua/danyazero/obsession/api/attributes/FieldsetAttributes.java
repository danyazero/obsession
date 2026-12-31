package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class FieldsetAttributes extends Attributes<FieldsetAttributes> {

	@AttributeDetails(value = "name", jsValue = "name")
	public FieldsetAttributes name(String name) {
		return self();
	}

}
