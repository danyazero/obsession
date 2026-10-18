package ua.danyazero;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class Longhands {

	private final Map<String, List<String>> direct = new LinkedHashMap<>();
	private final Map<String, List<String>> closures = new LinkedHashMap<>();
	private final List<String> duplicates = new ArrayList<>();
	private final Problems problems;

	Longhands(List<StylesReader.Property> properties, Problems problems) {
    	this.problems = problems;
     
	    for (var property : properties) {
			var declared = property.longhands() == null ? List.<String>of() : property.longhands();
			if (direct.putIfAbsent(property.property(), declared) != null) {
    			duplicates.add(property.property());
			}
		}
		direct.keySet().forEach(it -> closures.put(it, closure(it)));
		validate();
	}

	List<String> closureOf(String property) {
    	return closures.getOrDefault(property, List.of());
	}

	private void validate() {
        duplicates.forEach(property -> declaredTwice(property));
	
        direct.forEach((property, longhands) -> longhands.stream()
                .filter(longhand -> !direct.containsKey(longhand))
                .forEach(longhand -> undeclared(property, longhand)));
	
        closures.forEach((property, closure) -> {
            if (closure.contains(property)) cyclic(property);
        });
        
	}

	private List<String> closure(String property) {
    	var result = new ArrayList<String>();
    	var queue = new ArrayList<>(List.of(property));
        for (int i = 0; i < queue.size(); i++) {
            for (var longhand : direct.getOrDefault(queue.get(i), List.of())) {
                if (!result.contains(longhand)) {
                    result.add(longhand);
                    queue.add(longhand);
                }
            }
        }
        
		return result;
	}

	private void declaredTwice(String property) {
	    problems.error("styles.yaml", "'" + property + "' is declared twice. One property is one entry, "
               + "and several signatures are several forms of it.");
    }
	
    private void undeclared(String property, String longhand) {
        problems.error("styles.yaml", "'" + property + "' names longhand '" + longhand
                       + "', which no entry declares.");
    }
	
    private void cyclic(String property) {
        problems.error("styles.yaml", "'" + property + "' is reachable from its own longhands, "
                       + "so the closure has no base case.");
    }
    
}