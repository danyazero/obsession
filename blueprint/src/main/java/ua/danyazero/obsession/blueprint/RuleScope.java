package ua.danyazero.obsession.blueprint;

public sealed interface RuleScope {

    RuleScope PLAIN = new Plain();
    
    record Plain() implements RuleScope { };
    
    record Pseudo(String selector, int order) implements RuleScope { };
    
    record Grouped(String group, String state, int order) implements RuleScope { };
    
}