package ua.danyazero;

import java.util.ArrayList;
import java.util.List;

final class JavaClass {
    private final String packageName;
    private final String name;
    private final String header;
    private final String self;
    private final List<String> methods = new ArrayList<>();

    JavaClass(String packageName, String name, String header, String self) {
        this.packageName = packageName;
        this.name = name;
        this.header = header;
        this.self = self;
    }

    String packageName() {
        return packageName;
    }

    String name() {
        return name;
    }

    String self() {
        return self;
    }

    void add(String method) {
        methods.add(method);
    }

    String render() {
        var out = new StringBuilder(header);
        methods.forEach(out::append);
        return out.append("}").toString();
    }
}
