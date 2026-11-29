package ua.danyazero.obsession.generator.names;

import ua.danyazero.obsession.plan.Address;
import ua.danyazero.obsession.plan.BoundaryId;

import java.util.regex.Pattern;

public record UnitName(
        String value
) {
    private final static Pattern NAME_PATTERN = Pattern.compile("[a-z][a-z0-9]*(_[ietfs][0-9]+)*");
    private final static Pattern CREATED_PATTERN = Pattern.compile(".*_[ietfs][0-9].*");

    public UnitName {
        if (!NAME_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("A unit name is the hash of a component and the path to the unit, but is '" + value + "'");
        }
    }

    public static UnitName of(String hash) {
        return new UnitName(hash);
    }

    public UnitName row(BoundaryId list) {
        return nested("_i", list);
    }

    public UnitName empty(BoundaryId list) {
        return nested("_e", list);
    }

    public UnitName whenTrue(BoundaryId condition) {
        return nested("_t", condition);
    }

    public UnitName whenFalse(BoundaryId condition) {
        return nested("_f", condition);
    }

    public UnitName slot(BoundaryId content) {
        return nested("_s", content);
    }

    public boolean isCreatedPath() {
        return CREATED_PATTERN.matcher(value).matches();
    }

    public String function() {
        return "U_" + value;
    }

    public String template() {
        return "T_" + value;
    }

    public String descriptor() {
        return "D_" + value;
    }

    public String handler(String event, Address address) {
        return value + "$" + event + "$" + address.value();
    }

    @Override
    public String toString() {
        return value;
    }

    private UnitName nested(String segment, BoundaryId id) {
        return new UnitName(value + segment + id.value());
    }
}
