package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ButtonAttributes extends Attributes<ButtonAttributes> {

	@AttributeDetails(value = "type", jsValue = "type")
	public ButtonAttributes type(String type) {
		return self();
	}

	@AttributeDetails(value = "name", jsValue = "name")
	public ButtonAttributes name(String name) {
		return self();
	}

	@AttributeDetails(value = "value", jsValue = "value")
	public ButtonAttributes value(String value) {
		return self();
	}

}
