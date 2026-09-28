package ua.danyazero.obsession.api.style;

public enum Selector implements Keyword {
	HTML("html"),
	BODY("body"),
	ROOT(":root"),
	EVERY("*");

	private final String css;

	Selector(String css) {
		this.css = css;
	}

	@Override
	public String css() {
		return css;
	}
}
