package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveFormAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveFormAttributes<T>> {

	@AttributeDetails(value = "name", jsValue = "name")
	public ReactiveFormAttributes<T> name(String name) {
		return self();
	}

	@AttributeDetails(value = "action", jsValue = "action", kind = AttributeKind.URL)
	public ReactiveFormAttributes<T> action(String action) {
		return self();
	}

	@AttributeDetails(value = "method", jsValue = "method")
	public ReactiveFormAttributes<T> method(String method) {
		return self();
	}

	@AttributeDetails(value = "novalidate", jsValue = "noValidate", kind = AttributeKind.BOOLEAN)
	public ReactiveFormAttributes<T> noValidate(boolean noValidate) {
		return self();
	}

	@AttributeDetails(value = "autocomplete", jsValue = "autocomplete")
	public ReactiveFormAttributes<T> autocomplete(String autocomplete) {
		return self();
	}

}
