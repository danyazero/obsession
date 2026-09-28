package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;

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

	@AttributeDetails(value = "checked", jsValue = "checked")
	public InputAttributes checked(boolean checked) {
		return self();
	}

	@AttributeDetails(value = "required", jsValue = "required")
	public InputAttributes required(boolean required) {
		return self();
	}

}
