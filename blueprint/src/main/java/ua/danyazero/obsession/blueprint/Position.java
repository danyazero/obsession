package ua.danyazero.obsession.blueprint;

public record Position(
    long line,
    long column
) {
	public static final Position NONE = new Position(-1, -1);

    public boolean isNopos() {
        return equals(NONE);
    }
    
    @Override
	public String toString() {
		return isNopos() ? "NOPOS" : line + ":" + column;
	}
}