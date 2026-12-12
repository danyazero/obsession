package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveBaseAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveBaseAttributes<T>> {

	@AttributeDetails(value = "href", jsValue = "href", kind = AttributeKind.URL)
	public ReactiveBaseAttributes<T> href(String href) {
		return self();
	}

	@AttributeDetails(value = "target", jsValue = "target")
	public ReactiveBaseAttributes<T> target(String target) {
		return self();
	}

}
