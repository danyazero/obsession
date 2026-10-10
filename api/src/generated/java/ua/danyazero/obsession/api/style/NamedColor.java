package ua.danyazero.obsession.api.style;

public enum NamedColor implements Keyword, Color {
	BLACK("black"),
	WHITE("white"),
	RED("red"),
	GREEN("green"),
	BLUE("blue"),
	@CssKeyword("aliceblue") ALICE_BLUE("aliceblue"),
	@CssKeyword("rebeccapurple") REBECCA_PURPLE("rebeccapurple");

	private final String css;

	NamedColor(String css) {
		this.css = css;
	}

	@Override
	public String css() {
		return css;
	}
}
