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

}
