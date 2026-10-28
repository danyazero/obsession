package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.Hash;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class ComponentId {

    static final int LENGTH = 6;

    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz234567";

    private ComponentId() { }

    static String of(String qualifiedName) {
        var bits = firstBytes(Hash.digest(qualifiedName.getBytes(StandardCharsets.UTF_8)));

        var id = new StringBuilder(LENGTH);
        id.append((char) ('a' + Long.remainderUnsigned(bits, 26)));
        bits = Long.divideUnsigned(bits, 26);

        for (int i = 1; i < LENGTH; i++) {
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

}
