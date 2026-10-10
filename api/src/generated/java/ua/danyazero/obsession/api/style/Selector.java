package ua.danyazero.obsession.api.style;

public enum Selector implements Keyword {
	HTML("html"),
	BODY("body"),
	@CssKeyword(":root") ROOT(":root"),
	@CssKeyword("*") EVERY("*");

	private final String css;

	Selector(String css) {
		this.css = css;
	}

	@Override
	public String css() {
		return css;
	}
}
