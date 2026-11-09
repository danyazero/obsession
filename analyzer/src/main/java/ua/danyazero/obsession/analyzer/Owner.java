package ua.danyazero.obsession.analyzer;

import java.util.HashMap;
import java.util.Map;

public class Owner {
    private final String qualifiedName;
    private final boolean isReactive;
    private final Map<String, Integer> shownSlots = new HashMap<>();

    public Owner(String qualifiedName, boolean isReactive) {
        this.qualifiedName = qualifiedName;
        this.isReactive = isReactive;
    }

    public int showSlot(String name) {
        return shownSlots.merge(name, 1, Integer::sum);
    }

    public boolean showsSlot(String name) {
        return shownSlots.containsKey(name);
    }

    public String getQualifiedName() {
        return qualifiedName;
    }

    public boolean isReactive() {
        return isReactive;
    }

}
