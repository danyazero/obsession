package ua.danyazero.obsession.api.style;

import java.util.regex.Pattern;

public final class Css {

	public static final String HEX = "#([0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})";
	public static final String FAMILY = "[A-Za-z0-9 _-]+";

	private Css() {
	}

	@CssFormat("{0}px")
	public static Length px(int value) {
		return new CssText(value + "px");
	}

	@CssFormat("{0}px")
	public static Length px(double value) {
		return new CssText(value + "px");
	}

	@CssFormat("{0}%")
	public static Length percent(int value) {
		return new CssText(value + "%");
	}

	@CssFormat("{0}%")
	public static Length percent(double value) {
		return new CssText(value + "%");
	}

	@CssFormat("{0}em")
	public static Length em(int value) {
		return new CssText(value + "em");
	}

	@CssFormat("{0}em")
	public static Length em(double value) {
		return new CssText(value + "em");
	}

	@CssFormat("{0}rem")
	public static Length rem(int value) {
		return new CssText(value + "rem");
	}

	@CssFormat("{0}rem")
	public static Length rem(double value) {
		return new CssText(value + "rem");
	}

	@CssFormat("{0}vw")
	public static Length vw(int value) {
		return new CssText(value + "vw");
	}

	@CssFormat("{0}vw")
	public static Length vw(double value) {
		return new CssText(value + "vw");
	}

	@CssFormat("{0}vh")
	public static Length vh(int value) {
		return new CssText(value + "vh");
	}

	@CssFormat("{0}vh")
	public static Length vh(double value) {
		return new CssText(value + "vh");
	}

	@CssFormat(value = "{0}", pattern = HEX)
	public static Color hex(String hex) {
		return new CssText(requireMatch(hex, HEX));
	}

	@CssFormat("rgb({0}, {1}, {2})")
	public static Color rgb(int red, int green, int blue) {
		return new CssText("rgb(" + red + ", " + green + ", " + blue + ")");
	}

	@CssFormat("rgba({0}, {1}, {2}, {3})")
	public static Color rgba(int red, int green, int blue, double alpha) {
		return new CssText("rgba(" + red + ", " + green + ", " + blue + ", " + alpha + ")");
	}

	@CssFormat(value = "\"{0}\"", pattern = FAMILY)
	public static FontFamily family(String name) {
		return new CssText("\"" + requireMatch(name, FAMILY) + "\"");
	}

	private static String requireMatch(String value, String pattern) {
		if (value == null || !Pattern.matches(pattern, value)) {
			throw new IllegalArgumentException("'" + value + "' does not match " + pattern);
		}
		return value;
	}

}
