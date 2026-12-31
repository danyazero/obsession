package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class OptionAttributes extends Attributes<OptionAttributes> {

	@AttributeDetails(value = "value", jsValue = "value")
	public OptionAttributes value(String value) {
		return self();
	}

	@AttributeDetails(value = "selected", jsValue = "selected", kind = AttributeKind.BOOLEAN)
	public OptionAttributes selected(boolean selected) {
		return self();
	}

	@AttributeDetails(value = "label", jsValue = "label")
	public OptionAttributes label(String label) {
		return self();
	}

}
