package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class LabelAttributes extends Attributes<LabelAttributes> {

	@AttributeDetails(value = "for", jsValue = "htmlFor")
	public LabelAttributes htmlFor(String htmlFor) {
		return self();
	}

}
