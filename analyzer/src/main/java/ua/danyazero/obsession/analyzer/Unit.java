package ua.danyazero.obsession.analyzer;

public class Unit {
    private final String qualifiedName;
    private final PropReads reads = new PropReads();
    private final boolean isReactive;

    public Unit(String qualifiedName, boolean isReactive) {
        this.qualifiedName = qualifiedName;
        this.isReactive = isReactive;
    }

    public PropReads getReads() {
        return reads;
    }

    public String getQualifiedName() {
        return qualifiedName;
    }

    public boolean isReactive() {
        return isReactive;
    }

}
