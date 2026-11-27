package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveAnchorAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveAnchorAttributes<T>> {

	@AttributeDetails(value = "href", jsValue = "href", kind = AttributeKind.URL)
	public ReactiveAnchorAttributes<T> href(String href) {
		return self();
	}

	@AttributeDetails(value = "target", jsValue = "target")
	public ReactiveAnchorAttributes<T> target(String target) {
		return self();
	}

	@AttributeDetails(value = "rel", jsValue = "rel")
	public ReactiveAnchorAttributes<T> rel(String rel) {
		return self();
	}

	@AttributeDetails(value = "download", jsValue = "download")
	public ReactiveAnchorAttributes<T> download(String download) {
		return self();
	}

	@AttributeDetails(value = "title", jsValue = "title")
	public ReactiveAnchorAttributes<T> title(String title) {
		return self();
	}

}
