package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class FormAttributes extends Attributes<FormAttributes> {

	@AttributeDetails(value = "name", jsValue = "name")
	public FormAttributes name(String name) {
		return self();
	}

	@AttributeDetails(value = "action", jsValue = "action", kind = AttributeKind.URL)
	public FormAttributes action(String action) {
		return self();
	}

	@AttributeDetails(value = "method", jsValue = "method")
	public FormAttributes method(String method) {
		return self();
	}

	@AttributeDetails(value = "novalidate", jsValue = "noValidate", kind = AttributeKind.BOOLEAN)
	public FormAttributes noValidate(boolean noValidate) {
		return self();
	}

	@AttributeDetails(value = "autocomplete", jsValue = "autocomplete")
	public FormAttributes autocomplete(String autocomplete) {
		return self();
	}

}
