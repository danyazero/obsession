package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.style.Style;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class Attributes<T extends Attributes<T>> {

	@SuppressWarnings("unchecked")
	public T self() {
		return (T) this;
	}

	@AttributeDetails(value = "class", jsValue = "className", kind = AttributeKind.CLASS)
	public T cls(String cls) {
		return self();
	}

	@AttributeDetails(value = "id", jsValue = "id")
	public T id(String id) {
		return self();
	}

	@AttributeDetails(value = "disabled", jsValue = "disabled", kind = AttributeKind.BOOLEAN)
	public T disabled(boolean disabled) {
		return self();
	}

	@AttributeDetails(value = "contenteditable", jsValue = "contentEditable", kind = AttributeKind.VALUE)
	public T contentEditable(boolean contentEditable) {
		return self();
	}

	@AttributeDetails(value = "style", jsValue = "style", type = AttributeType.STYLE)
	public T style(Style... style) {
		return self();
	}

	@AttributeDetails(value = "aria-label", jsValue = "ariaLabel")
	public T ariaLabel(String ariaLabel) {
		return self();
	}

}
