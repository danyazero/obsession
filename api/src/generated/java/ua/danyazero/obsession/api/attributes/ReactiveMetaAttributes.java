package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveMetaAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveMetaAttributes<T>> {

	@AttributeDetails(value = "name", jsValue = "name")
	public ReactiveMetaAttributes<T> name(String name) {
		return self();
	}

	@AttributeDetails(value = "media", jsValue = "media")
	public ReactiveMetaAttributes<T> media(String media) {
		return self();
	}

	@AttributeDetails(value = "property", jsValue = "property")
	public ReactiveMetaAttributes<T> property(String property) {
		return self();
	}

	@AttributeDetails(value = "content", jsValue = "content")
	public ReactiveMetaAttributes<T> content(String content) {
		return self();
	}

	@AttributeDetails(value = "http-equiv", jsValue = "httpEquiv")
	public ReactiveMetaAttributes<T> httpEquiv(String httpEquiv) {
		return self();
	}

}
