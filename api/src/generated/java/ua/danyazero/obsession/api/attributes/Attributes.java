package ua.danyazero.obsession.api.attributes;

public class Attributes<T extends Attributes<T>> {

	@SuppressWarnings("unchecked")
	public T self() {
		return (T) this;
	}

	@AttributeDetails(value = "class", jsValue = "className")
	public T cls(String cls) {
		return self();
	}

	@AttributeDetails(value = "id", jsValue = "id")
	public T id(String id) {
		return self();
	}

	@AttributeDetails(value = "disabled", jsValue = "disabled")
	public T disabled(boolean disabled) {
		return self();
	}

	@AttributeDetails(value = "contenteditable", jsValue = "contentEditable", presence = false)
	public T contentEditable(boolean contentEditable) {
		return self();
	}

}
