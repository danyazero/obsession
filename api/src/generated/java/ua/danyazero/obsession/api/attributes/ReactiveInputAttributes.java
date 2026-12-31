package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveInputAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveInputAttributes<T>> {

	@AttributeDetails(value = "type", jsValue = "type")
	public ReactiveInputAttributes<T> type(String type) {
		return self();
	}

	@AttributeDetails(value = "name", jsValue = "name")
	public ReactiveInputAttributes<T> name(String name) {
		return self();
	}

	@AttributeDetails(value = "value", jsValue = "value")
	public ReactiveInputAttributes<T> value(String value) {
		return self();
	}

	@AttributeDetails(value = "checked", jsValue = "checked", kind = AttributeKind.BOOLEAN)
	public ReactiveInputAttributes<T> checked(boolean checked) {
		return self();
	}

	@AttributeDetails(value = "required", jsValue = "required", kind = AttributeKind.BOOLEAN)
	public ReactiveInputAttributes<T> required(boolean required) {
		return self();
	}

	@AttributeDetails(value = "placeholder", jsValue = "placeholder")
	public ReactiveInputAttributes<T> placeholder(String placeholder) {
		return self();
	}

	@AttributeDetails(value = "min", jsValue = "min")
	public ReactiveInputAttributes<T> min(String min) {
		return self();
	}

	@AttributeDetails(value = "max", jsValue = "max")
	public ReactiveInputAttributes<T> max(String max) {
		return self();
	}

	@AttributeDetails(value = "step", jsValue = "step")
	public ReactiveInputAttributes<T> step(String step) {
		return self();
	}

	@AttributeDetails(value = "maxlength", jsValue = "maxLength")
	public ReactiveInputAttributes<T> maxLength(int maxLength) {
		return self();
	}

	@AttributeDetails(value = "readonly", jsValue = "readOnly", kind = AttributeKind.BOOLEAN)
	public ReactiveInputAttributes<T> readOnly(boolean readOnly) {
		return self();
	}

	@AttributeDetails(value = "autocomplete", jsValue = "autocomplete")
	public ReactiveInputAttributes<T> autocomplete(String autocomplete) {
		return self();
	}

}
