package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class SelectAttributes extends Attributes<SelectAttributes> {

	@AttributeDetails(value = "name", jsValue = "name")
	public SelectAttributes name(String name) {
		return self();
	}

	@AttributeDetails(value = "required", jsValue = "required", kind = AttributeKind.BOOLEAN)
	public SelectAttributes required(boolean required) {
		return self();
	}

	@AttributeDetails(value = "autocomplete", jsValue = "autocomplete")
	public SelectAttributes autocomplete(String autocomplete) {
		return self();
	}

}
