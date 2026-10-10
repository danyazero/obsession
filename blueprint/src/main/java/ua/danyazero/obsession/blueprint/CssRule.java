package ua.danyazero.obsession.blueprint;

public record CssRule(
    String className,
    RuleScope scope,
    String property,
    String value,
    int coverage
) { }