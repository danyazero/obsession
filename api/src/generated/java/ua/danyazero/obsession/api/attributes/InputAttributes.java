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

	@AttributeDetails(value = "placeholder", jsValue = "placeholder")
	public InputAttributes placeholder(String placeholder) {
		return self();
	}

	@AttributeDetails(value = "min", jsValue = "min")
	public InputAttributes min(String min) {
		return self();
	}

	@AttributeDetails(value = "max", jsValue = "max")
	public InputAttributes max(String max) {
		return self();
	}

	@AttributeDetails(value = "step", jsValue = "step")
	public InputAttributes step(String step) {
		return self();
	}

	@AttributeDetails(value = "maxlength", jsValue = "maxLength")
	public InputAttributes maxLength(int maxLength) {
		return self();
	}

	@AttributeDetails(value = "readonly", jsValue = "readOnly", kind = AttributeKind.BOOLEAN)
	public InputAttributes readOnly(boolean readOnly) {
		return self();
	}

	@AttributeDetails(value = "autocomplete", jsValue = "autocomplete")
	public InputAttributes autocomplete(String autocomplete) {
		return self();
	}

}
