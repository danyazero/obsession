package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class RuntimeNameTest {

    private static final Pattern EXPORT = Pattern.compile("[A-Za-z][A-Za-z0-9]*");

    @Test
    void eachExport_isAPlainIdentifier_andOccursOneTime() {
        var wrong = Arrays.stream(RuntimeName.values())
                .map(RuntimeName::export)
                .filter(export -> !EXPORT.matcher(export).matches())
                .toList();
        var exports = new HashSet<String>();
        var repeated = Arrays.stream(RuntimeName.values())
                .map(RuntimeName::export)
                .filter(export -> !exports.add(export))
                .toList();

        assertEquals(List.of(), wrong);
        assertEquals(List.of(), repeated);
    }
}
