package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class InputAttributes extends Attributes<InputAttributes> {

	@AttributeDetails(value = "type", jsValue = "type")
	public InputAttributes type(String type) {
		return self();
	}

	@AttributeDetails(value = "name", jsValue = "name")
	public InputAttributes name(String name) {
		return self();
	}

	@AttributeDetails(value = "value", jsValue = "value")
	public InputAttributes value(String value) {
		return self();
	}

	@AttributeDetails(value = "checked", jsValue = "checked", kind = AttributeKind.BOOLEAN)
	public InputAttributes checked(boolean checked) {
		return self();
	}

	@AttributeDetails(value = "required", jsValue = "required", kind = AttributeKind.BOOLEAN)
	public InputAttributes required(boolean required) {
		return self();
	}

}
