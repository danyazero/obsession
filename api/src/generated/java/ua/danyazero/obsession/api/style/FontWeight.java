package ua.danyazero.obsession.api.style;

public enum FontWeight implements Keyword {
	NORMAL("normal"),
	BOLD("bold"),
	LIGHT("300"),
	SEMI_BOLD("600"),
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
