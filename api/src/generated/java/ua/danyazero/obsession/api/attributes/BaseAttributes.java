package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class BaseAttributes extends Attributes<BaseAttributes> {

	@AttributeDetails(value = "href", jsValue = "href", kind = AttributeKind.URL)
	public BaseAttributes href(String href) {
		return self();
	}

	@AttributeDetails(value = "target", jsValue = "target")
	public BaseAttributes target(String target) {
		return self();
	}

}
