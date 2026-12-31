package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveFieldsetAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveFieldsetAttributes<T>> {

	@AttributeDetails(value = "name", jsValue = "name")
	public ReactiveFieldsetAttributes<T> name(String name) {
		return self();
	}

}
