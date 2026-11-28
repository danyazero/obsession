package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ReactiveLabelAttributes<T extends HTMLElement>
		extends ReactiveElementAttributes<T, ReactiveLabelAttributes<T>> {

	@AttributeDetails(value = "for", jsValue = "htmlFor")
	public ReactiveLabelAttributes<T> htmlFor(String htmlFor) {
		return self();
	}

}
