package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class MetaAttributes extends Attributes<MetaAttributes> {

	@AttributeDetails(value = "name", jsValue = "name")
	public MetaAttributes name(String name) {
		return self();
	}

	@AttributeDetails(value = "media", jsValue = "media")
	public MetaAttributes media(String media) {
		return self();
	}

	@AttributeDetails(value = "property", jsValue = "property")
	public MetaAttributes property(String property) {
		return self();
	}

	@AttributeDetails(value = "content", jsValue = "content")
	public MetaAttributes content(String content) {
		return self();
	}

	@AttributeDetails(value = "http-equiv", jsValue = "httpEquiv")
	public MetaAttributes httpEquiv(String httpEquiv) {
		return self();
	}

}
