package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.AttributeKind;

public class ImageAttributes extends Attributes<ImageAttributes> {

	@AttributeDetails(value = "src", jsValue = "src", kind = AttributeKind.URL)
	public ImageAttributes src(String src) {
		return self();
	}

	@AttributeDetails(value = "alt", jsValue = "alt")
	public ImageAttributes alt(String alt) {
		return self();
	}

	@AttributeDetails(value = "width", jsValue = "width")
	public ImageAttributes width(int width) {
		return self();
	}

	@AttributeDetails(value = "height", jsValue = "height")
	public ImageAttributes height(int height) {
		return self();
	}

}
