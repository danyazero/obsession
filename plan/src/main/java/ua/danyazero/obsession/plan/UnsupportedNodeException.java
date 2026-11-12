package ua.danyazero.obsession.plan;

public class UnsupportedNodeException extends RuntimeException {
    private final String owner;
    private final String node;

    public UnsupportedNodeException(String owner, String node) {
        super(owner + " has " + node + " in its view, and the plan does not support it yet");
        this.owner = owner;
        this.node = node;
    }

    public String owner() {
        return owner;
    }

    public String node() {
        return node;
    }
}
