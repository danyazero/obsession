package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveLinkAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveLinkAttributes<T>> {

	@AttributeDetails(value = "href", jsValue = "href", kind = AttributeKind.URL)
	public ReactiveLinkAttributes<T> href(String href) {
		return self();
	}

	@AttributeDetails(value = "rel", jsValue = "rel")
	public ReactiveLinkAttributes<T> rel(String rel) {
		return self();
	}

	@AttributeDetails(value = "title", jsValue = "title")
	public ReactiveLinkAttributes<T> title(String title) {
		return self();
	}

	@AttributeDetails(value = "type", jsValue = "type")
	public ReactiveLinkAttributes<T> type(String type) {
		return self();
	}

	@AttributeDetails(value = "media", jsValue = "media")
	public ReactiveLinkAttributes<T> media(String media) {
		return self();
	}

	@AttributeDetails(value = "sizes", jsValue = "sizes")
	public ReactiveLinkAttributes<T> sizes(String sizes) {
		return self();
	}

	@AttributeDetails(value = "hreflang", jsValue = "hreflang")
	public ReactiveLinkAttributes<T> hreflang(String hreflang) {
		return self();
	}

	@AttributeDetails(value = "crossorigin", jsValue = "crossOrigin")
	public ReactiveLinkAttributes<T> crossOrigin(String crossOrigin) {
		return self();
	}

	@AttributeDetails(value = "as", jsValue = "as")
	public ReactiveLinkAttributes<T> as(String as) {
		return self();
	}

	@AttributeDetails(value = "integrity", jsValue = "integrity")
	public ReactiveLinkAttributes<T> integrity(String integrity) {
		return self();
	}

}
