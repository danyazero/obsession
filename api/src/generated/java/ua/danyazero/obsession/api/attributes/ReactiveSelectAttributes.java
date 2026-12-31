package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveSelectAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveSelectAttributes<T>> {

	@AttributeDetails(value = "name", jsValue = "name")
	public ReactiveSelectAttributes<T> name(String name) {
		return self();
	}

	@AttributeDetails(value = "required", jsValue = "required", kind = AttributeKind.BOOLEAN)
	public ReactiveSelectAttributes<T> required(boolean required) {
		return self();
	}

	@AttributeDetails(value = "autocomplete", jsValue = "autocomplete")
	public ReactiveSelectAttributes<T> autocomplete(String autocomplete) {
		return self();
	}

}
