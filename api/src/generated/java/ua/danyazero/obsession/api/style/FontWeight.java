package ua.danyazero.obsession.api.style;

public enum FontWeight implements Keyword {
	NORMAL("normal"),
	BOLD("bold"),
	@CssKeyword("300") LIGHT("300"),
	@CssKeyword("600") SEMI_BOLD("600"),
	INHERIT("inherit"),
	INITIAL("initial"),
	UNSET("unset"),
	REVERT("revert");

	private final String css;

	FontWeight(String css) {
		this.css = css;
	}

	@Override
	public String css() {
		return css;
	}
}
