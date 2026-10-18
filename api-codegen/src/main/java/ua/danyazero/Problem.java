package ua.danyazero;

public record Problem(
    Severity severity,
    String source,
    String message
) {
}