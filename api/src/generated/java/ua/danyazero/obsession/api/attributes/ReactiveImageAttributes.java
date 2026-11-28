package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveImageAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveImageAttributes<T>> {

	@AttributeDetails(value = "src", jsValue = "src", kind = AttributeKind.URL)
	public ReactiveImageAttributes<T> src(String src) {
		return self();
	}

	@AttributeDetails(value = "alt", jsValue = "alt")
	public ReactiveImageAttributes<T> alt(String alt) {
		return self();
	}

	@AttributeDetails(value = "width", jsValue = "width")
	public ReactiveImageAttributes<T> width(int width) {
		return self();
	}

	@AttributeDetails(value = "height", jsValue = "height")
	public ReactiveImageAttributes<T> height(int height) {
		return self();
	}

}
