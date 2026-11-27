package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class AnchorAttributes extends Attributes<AnchorAttributes> {

	@AttributeDetails(value = "href", jsValue = "href", kind = AttributeKind.URL)
	public AnchorAttributes href(String href) {
		return self();
	}

	@AttributeDetails(value = "target", jsValue = "target")
	public AnchorAttributes target(String target) {
		return self();
	}

	@AttributeDetails(value = "rel", jsValue = "rel")
	public AnchorAttributes rel(String rel) {
		return self();
	}

	@AttributeDetails(value = "download", jsValue = "download")
	public AnchorAttributes download(String download) {
		return self();
	}

	@AttributeDetails(value = "title", jsValue = "title")
	public AnchorAttributes title(String title) {
		return self();
	}

}
