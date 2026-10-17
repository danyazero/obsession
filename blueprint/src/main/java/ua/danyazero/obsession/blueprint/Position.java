package ua.danyazero.obsession.blueprint;

public record Position(
    String file,
    long line,
    long column
) {
	public static final Position NONE = new Position(null, -1, -1);

    public boolean isNopos() {
        return this == NONE;
    }
    
    @Override
	public String toString() {
		if (isNopos()) return "NOPOS";
		return file + ":" + line + ":" + column;
	}
}