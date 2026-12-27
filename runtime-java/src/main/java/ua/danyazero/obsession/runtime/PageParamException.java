package ua.danyazero.obsession.runtime;

public class PageParamException extends RuntimeException {

    public PageParamException(String message) {
        super(message);
    }

    public PageParamException(String message, Throwable cause) {
        super(message, cause);
    }
}
