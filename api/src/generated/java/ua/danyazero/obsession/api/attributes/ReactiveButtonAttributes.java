package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveButtonAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveButtonAttributes<T>> {

	@AttributeDetails(value = "type", jsValue = "type")
	public ReactiveButtonAttributes<T> type(String type) {
		return self();
	}

	@AttributeDetails(value = "name", jsValue = "name")
	public ReactiveButtonAttributes<T> name(String name) {
		return self();
	}

	@AttributeDetails(value = "value", jsValue = "value")
	public ReactiveButtonAttributes<T> value(String value) {
		return self();
	}

}
