package ua.danyazero.obsession.linker.id;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.diagnostics.Severity;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;

import static ua.danyazero.obsession.linker.Units.frameOf;

public class IdStage {

    static final int ID_LENGTH = 6;

    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz234567";

    private IdStage() { }

    public static Ids of(Closure closure, Diagnostics diagnostics) {
        return of(closure, IdStage::componentId, diagnostics);
    }

    static Ids of(Closure closure, Function<String, String> idOf, Diagnostics diagnostics) {
        var byName = new LinkedHashMap<String, String>();
        var owners = new HashMap<String, Unit>();

        for (var unit : closure.units().values()) {
            var id = idOf.apply(unit.qualifiedName());
            byName.put(unit.qualifiedName(), id);

            var first = owners.putIfAbsent(id, unit);
            if (first != null) diagnostics.report(collision(first, unit, id));
        }

        return new Ids(byName);
    }

    static String componentId(String qualifiedName) {
        var bits = firstBytes(Hash.digest(qualifiedName.getBytes(StandardCharsets.UTF_8)));

        var id = new StringBuilder(ID_LENGTH);
        id.append((char) ('a' + Long.remainderUnsigned(bits, 26)));
        bits = Long.divideUnsigned(bits, 26);

        for (int i = 1; i < ID_LENGTH; i++) {
            id.append(ALPHABET.charAt((int) (bits & 31)));
            bits >>>= 5;
        }

        return id.toString();
    }

    private static long firstBytes(byte[] hash) {
        long bits = 0;
        for (int i = 0; i < 8; i++) bits = (bits << 8) | (hash[i] & 0xFF);

        return bits;
    }

    private static Problem collision(Unit first, Unit second, String id) {
        return new Problem(ErrorCode.LINK_ID_COLLISION,
                List.of(first.qualifiedName(), second.qualifiedName(), id),
                Severity.ERROR,
                List.of(frameOf(first, Position.NONE), frameOf(second, Position.NONE))
        );
    }

}
