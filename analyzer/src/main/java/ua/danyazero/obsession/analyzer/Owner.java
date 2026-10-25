package ua.danyazero.obsession.analyzer;

public class Owner {
    private final String qualifiedName;
    private final boolean isReactive;

    public Owner(String qualifiedName, boolean isReactive) {
        this.qualifiedName = qualifiedName;
        this.isReactive = isReactive;
    }

    public String getQualifiedName() {
        return qualifiedName;
    }

    public boolean isReactive() {
        return isReactive;
    }

}
