package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveOptionAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveOptionAttributes<T>> {

	@AttributeDetails(value = "value", jsValue = "value")
	public ReactiveOptionAttributes<T> value(String value) {
		return self();
	}

	@AttributeDetails(value = "selected", jsValue = "selected", kind = AttributeKind.BOOLEAN)
	public ReactiveOptionAttributes<T> selected(boolean selected) {
		return self();
	}

	@AttributeDetails(value = "label", jsValue = "label")
	public ReactiveOptionAttributes<T> label(String label) {
		return self();
	}

}
