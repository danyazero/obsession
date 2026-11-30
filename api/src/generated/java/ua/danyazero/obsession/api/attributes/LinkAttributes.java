package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class LinkAttributes extends Attributes<LinkAttributes> {

	@AttributeDetails(value = "href", jsValue = "href", kind = AttributeKind.URL)
	public LinkAttributes href(String href) {
		return self();
	}

	@AttributeDetails(value = "rel", jsValue = "rel")
	public LinkAttributes rel(String rel) {
		return self();
	}

	@AttributeDetails(value = "title", jsValue = "title")
	public LinkAttributes title(String title) {
		return self();
	}

	@AttributeDetails(value = "type", jsValue = "type")
	public LinkAttributes type(String type) {
		return self();
	}

	@AttributeDetails(value = "media", jsValue = "media")
	public LinkAttributes media(String media) {
		return self();
	}

	@AttributeDetails(value = "sizes", jsValue = "sizes")
	public LinkAttributes sizes(String sizes) {
		return self();
	}

	@AttributeDetails(value = "hreflang", jsValue = "hreflang")
	public LinkAttributes hreflang(String hreflang) {
		return self();
	}

	@AttributeDetails(value = "crossorigin", jsValue = "crossOrigin")
	public LinkAttributes crossOrigin(String crossOrigin) {
		return self();
	}

	@AttributeDetails(value = "as", jsValue = "as")
	public LinkAttributes as(String as) {
		return self();
	}

	@AttributeDetails(value = "integrity", jsValue = "integrity")
	public LinkAttributes integrity(String integrity) {
		return self();
	}

}
