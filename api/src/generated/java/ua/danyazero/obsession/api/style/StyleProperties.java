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

	@CssProperty("min-width")
	public S minWidth(LengthOrAuto value) {
		return self();
	}

	@CssProperty("min-height")
	public S minHeight(LengthOrAuto value) {
		return self();
	}

	@CssProperty("max-width")
	public S maxWidth(Length value) {
		return self();
	}

	@CssProperty("max-height")
	public S maxHeight(Length value) {
		return self();
	}

	@CssProperty("box-sizing")
	public S boxSizing(BoxSizing value) {
		return self();
	}

	@CssProperty(value = "margin", longhands = {"margin-top", "margin-right", "margin-bottom", "margin-left"})
	public S margin(LengthOrAuto all) {
		return self();
	}

	@CssProperty(value = "margin", longhands = {"margin-top", "margin-right", "margin-bottom", "margin-left"})
	public S margin(LengthOrAuto vertical, LengthOrAuto horizontal) {
		return self();
	}

	@CssProperty(value = "margin", longhands = {"margin-top", "margin-right", "margin-bottom", "margin-left"})
	public S margin(LengthOrAuto top, LengthOrAuto right, LengthOrAuto bottom, LengthOrAuto left) {
		return self();
	}

	@CssProperty("margin-top")
	public S marginTop(LengthOrAuto value) {
		return self();
	}

	@CssProperty("margin-right")
	public S marginRight(LengthOrAuto value) {
		return self();
	}

	@CssProperty("margin-bottom")
	public S marginBottom(LengthOrAuto value) {
		return self();
	}

	@CssProperty("margin-left")
	public S marginLeft(LengthOrAuto value) {
		return self();
	}

	@CssProperty(value = "padding", longhands = {"padding-top", "padding-right", "padding-bottom", "padding-left"})
	public S padding(Length all) {
		return self();
	}

	@CssProperty(value = "padding", longhands = {"padding-top", "padding-right", "padding-bottom", "padding-left"})
	public S padding(Length vertical, Length horizontal) {
		return self();
	}

	@CssProperty(value = "padding", longhands = {"padding-top", "padding-right", "padding-bottom", "padding-left"})
	public S padding(Length top, Length right, Length bottom, Length left) {
		return self();
	}

	@CssProperty("padding-top")
	public S paddingTop(Length value) {
		return self();
	}

	@CssProperty("padding-right")
	public S paddingRight(Length value) {
		return self();
	}

	@CssProperty("padding-bottom")
	public S paddingBottom(Length value) {
		return self();
	}

	@CssProperty("padding-left")
	public S paddingLeft(Length value) {
		return self();
	}

	@CssProperty("position")
	public S position(Position value) {
		return self();
	}

	@CssProperty(value = "overflow", longhands = {"overflow-x", "overflow-y"})
	public S overflow(Overflow all) {
		return self();
	}

	@CssProperty(value = "overflow", longhands = {"overflow-x", "overflow-y"})
	public S overflow(Overflow x, Overflow y) {
		return self();
	}

	@CssProperty("overflow-x")
	public S overflowX(Overflow value) {
		return self();
	}

	@CssProperty("overflow-y")
	public S overflowY(Overflow value) {
		return self();
	}

	@CssProperty("flex-direction")
	public S flexDirection(FlexDirection value) {
		return self();
	}

	@CssProperty("flex-wrap")
	public S flexWrap(FlexWrap value) {
		return self();
	}

	@CssProperty("flex-grow")
	public S flexGrow(double value) {
		return self();
	}

	@CssProperty("flex-shrink")
	public S flexShrink(double value) {
		return self();
	}

	@CssProperty("flex-basis")
	public S flexBasis(LengthOrAuto value) {
		return self();
	}

	@CssProperty("justify-content")
	public S justifyContent(JustifyContent value) {
		return self();
	}

	@CssProperty("align-content")
	public S alignContent(AlignContent value) {
		return self();
	}

	@CssProperty(value = "gap", longhands = {"row-gap", "column-gap"})
	public S gap(Length all) {
		return self();
	}

	@CssProperty(value = "gap", longhands = {"row-gap", "column-gap"})
	public S gap(Length row, Length column) {
		return self();
	}

	@CssProperty("row-gap")
	public S rowGap(Length value) {
		return self();
	}

	@CssProperty("column-gap")
	public S columnGap(Length value) {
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

	@CssProperty("font-size")
	public S fontSize(Length value) {
		return self();
	}

	@CssProperty("line-height")
	public S lineHeight(double value) {
		return self();
	}

	@CssProperty("line-height")
	public S lineHeight(Length value) {
		return self();
	}

	@CssProperty("text-align")
	public S textAlign(TextAlign value) {
		return self();
	}

	@CssProperty("text-decoration")
	public S textDecoration(TextDecoration value) {
		return self();
	}

	@CssProperty("text-transform")
	public S textTransform(TextTransform value) {
		return self();
	}

	@CssProperty("white-space")
	public S whiteSpace(WhiteSpace value) {
		return self();
	}

	@CssProperty(value = "border", longhands = {"border-width", "border-style", "border-color", "border-top", "border-right", "border-bottom", "border-left", "border-top-width", "border-right-width", "border-bottom-width", "border-left-width", "border-top-style", "border-right-style", "border-bottom-style", "border-left-style", "border-top-color", "border-right-color", "border-bottom-color", "border-left-color"})
	public S border(Length width, BorderStyle style, Color color) {
		return self();
	}

	@CssProperty(value = "border", longhands = {"border-width", "border-style", "border-color", "border-top", "border-right", "border-bottom", "border-left", "border-top-width", "border-right-width", "border-bottom-width", "border-left-width", "border-top-style", "border-right-style", "border-bottom-style", "border-left-style", "border-top-color", "border-right-color", "border-bottom-color", "border-left-color"})
	public S border(BorderStyle style) {
		return self();
	}

	@CssProperty(value = "border-width", longhands = {"border-top-width", "border-right-width", "border-bottom-width", "border-left-width"})
	public S borderWidth(Length all) {
		return self();
	}

	@CssProperty(value = "border-width", longhands = {"border-top-width", "border-right-width", "border-bottom-width", "border-left-width"})
	public S borderWidth(Length vertical, Length horizontal) {
		return self();
	}

	@CssProperty(value = "border-width", longhands = {"border-top-width", "border-right-width", "border-bottom-width", "border-left-width"})
	public S borderWidth(Length top, Length right, Length bottom, Length left) {
		return self();
	}

	@CssProperty(value = "border-style", longhands = {"border-top-style", "border-right-style", "border-bottom-style", "border-left-style"})
	public S borderStyle(BorderStyle all) {
		return self();
	}

	@CssProperty(value = "border-style", longhands = {"border-top-style", "border-right-style", "border-bottom-style", "border-left-style"})
	public S borderStyle(BorderStyle vertical, BorderStyle horizontal) {
		return self();
	}

	@CssProperty(value = "border-style", longhands = {"border-top-style", "border-right-style", "border-bottom-style", "border-left-style"})
	public S borderStyle(BorderStyle top, BorderStyle right, BorderStyle bottom, BorderStyle left) {
		return self();
	}

	@CssProperty(value = "border-color", longhands = {"border-top-color", "border-right-color", "border-bottom-color", "border-left-color"})
	public S borderColor(Color all) {
		return self();
	}

	@CssProperty(value = "border-color", longhands = {"border-top-color", "border-right-color", "border-bottom-color", "border-left-color"})
	public S borderColor(Color vertical, Color horizontal) {
		return self();
	}

	@CssProperty(value = "border-color", longhands = {"border-top-color", "border-right-color", "border-bottom-color", "border-left-color"})
	public S borderColor(Color top, Color right, Color bottom, Color left) {
		return self();
	}

	@CssProperty(value = "border-top", longhands = {"border-top-width", "border-top-style", "border-top-color"})
	public S borderTop(Length width, BorderStyle style, Color color) {
		return self();
	}

	@CssProperty(value = "border-top", longhands = {"border-top-width", "border-top-style", "border-top-color"})
	public S borderTop(BorderStyle style) {
		return self();
	}

	@CssProperty(value = "border-right", longhands = {"border-right-width", "border-right-style", "border-right-color"})
	public S borderRight(Length width, BorderStyle style, Color color) {
		return self();
	}

	@CssProperty(value = "border-right", longhands = {"border-right-width", "border-right-style", "border-right-color"})
	public S borderRight(BorderStyle style) {
		return self();
	}

	@CssProperty(value = "border-bottom", longhands = {"border-bottom-width", "border-bottom-style", "border-bottom-color"})
	public S borderBottom(Length width, BorderStyle style, Color color) {
		return self();
	}

	@CssProperty(value = "border-bottom", longhands = {"border-bottom-width", "border-bottom-style", "border-bottom-color"})
	public S borderBottom(BorderStyle style) {
		return self();
	}

	@CssProperty(value = "border-left", longhands = {"border-left-width", "border-left-style", "border-left-color"})
	public S borderLeft(Length width, BorderStyle style, Color color) {
		return self();
	}

	@CssProperty(value = "border-left", longhands = {"border-left-width", "border-left-style", "border-left-color"})
	public S borderLeft(BorderStyle style) {
		return self();
	}

	@CssProperty("border-top-width")
	public S borderTopWidth(Length value) {
		return self();
	}

	@CssProperty("border-top-style")
	public S borderTopStyle(BorderStyle value) {
		return self();
	}

	@CssProperty("border-top-color")
	public S borderTopColor(Color value) {
		return self();
	}

	@CssProperty("border-right-width")
	public S borderRightWidth(Length value) {
		return self();
	}

	@CssProperty("border-right-style")
	public S borderRightStyle(BorderStyle value) {
		return self();
	}

	@CssProperty("border-right-color")
	public S borderRightColor(Color value) {
		return self();
	}

	@CssProperty("border-bottom-width")
	public S borderBottomWidth(Length value) {
		return self();
	}

	@CssProperty("border-bottom-style")
	public S borderBottomStyle(BorderStyle value) {
		return self();
	}

	@CssProperty("border-bottom-color")
	public S borderBottomColor(Color value) {
		return self();
	}

	@CssProperty("border-left-width")
	public S borderLeftWidth(Length value) {
		return self();
	}

	@CssProperty("border-left-style")
	public S borderLeftStyle(BorderStyle value) {
		return self();
	}

	@CssProperty("border-left-color")
	public S borderLeftColor(Color value) {
		return self();
	}

	@CssProperty(value = "border-radius", longhands = {"border-top-left-radius", "border-top-right-radius", "border-bottom-right-radius", "border-bottom-left-radius"})
	public S borderRadius(Length all) {
		return self();
	}

	@CssProperty(value = "border-radius", longhands = {"border-top-left-radius", "border-top-right-radius", "border-bottom-right-radius", "border-bottom-left-radius"})
	public S borderRadius(Length topLeftAndBottomRight, Length topRightAndBottomLeft) {
		return self();
	}

	@CssProperty(value = "border-radius", longhands = {"border-top-left-radius", "border-top-right-radius", "border-bottom-right-radius", "border-bottom-left-radius"})
	public S borderRadius(Length topLeft, Length topRight, Length bottomRight, Length bottomLeft) {
		return self();
	}

	@CssProperty("border-top-left-radius")
	public S borderTopLeftRadius(Length value) {
		return self();
	}

	@CssProperty("border-top-right-radius")
	public S borderTopRightRadius(Length value) {
		return self();
	}

	@CssProperty("border-bottom-right-radius")
	public S borderBottomRightRadius(Length value) {
		return self();
	}

	@CssProperty("border-bottom-left-radius")
	public S borderBottomLeftRadius(Length value) {
		return self();
	}

	@CssProperty("opacity")
	public S opacity(double value) {
		return self();
	}

	@CssProperty("cursor")
	public S cursor(Cursor value) {
		return self();
	}

	@CssProperty("visibility")
	public S visibility(Visibility value) {
		return self();
	}

}
