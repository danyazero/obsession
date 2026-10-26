package ua.danyazero.obsession.blueprint.codec;

public class BlueprintFormatException extends RuntimeException {
    public BlueprintFormatException(String detail) { super(detail); }
    public BlueprintFormatException(String detail, Throwable cause) { super(detail, cause); }
}