package ua.danyazero.obsession.api.style;

public abstract class StyleProperties<S extends StyleProperties<S>> {

	@SuppressWarnings("unchecked")
	protected S self() {
		return (S) this;
	}

	@CssProperty("display")
	public S display(Display value) {
		return self();
	}

	@CssProperty("z-index")
	public S zIndex(int value) {
		return self();
	}

	@CssProperty("width")
	public S width(LengthOrAuto value) {
		return self();
	}

	@CssProperty("height")
	public S height(LengthOrAuto value) {
		return self();
	}

	@CssProperty("top")
	public S top(LengthOrAuto value) {
		return self();
	}

	@CssProperty("right")
	public S right(LengthOrAuto value) {
		return self();
	}

	@CssProperty("bottom")
	public S bottom(LengthOrAuto value) {
		return self();
	}

	@CssProperty("left")
	public S left(LengthOrAuto value) {
		return self();
	}

	@CssProperty(value = "inset", longhands = {"top", "right", "bottom", "left"})
	public S inset(LengthOrAuto all) {
		return self();
	}

	@CssProperty(value = "inset", longhands = {"top", "right", "bottom", "left"})
	public S inset(LengthOrAuto vertical, LengthOrAuto horizontal) {
		return self();
	}

	@CssProperty(value = "inset", longhands = {"top", "right", "bottom", "left"})
	public S inset(LengthOrAuto top, LengthOrAuto right, LengthOrAuto bottom, LengthOrAuto left) {
		return self();
	}

	@CssProperty("align-items")
	public S alignItems(AlignItems value) {
		return self();
	}

	@CssProperty("align-self")
	public S alignSelf(AlignSelf value) {
		return self();
	}

	@CssProperty("color")
	public S color(Color value) {
		return self();
	}

	@CssProperty("background-color")
	public S backgroundColor(Color value) {
		return self();
	}

	@CssProperty("font-weight")
	public S fontWeight(FontWeight value) {
		return self();
	}

	@CssProperty(value = "font-family", separator = ", ")
	public S fontFamily(FontFamily... families) {
		return self();
	}

}
