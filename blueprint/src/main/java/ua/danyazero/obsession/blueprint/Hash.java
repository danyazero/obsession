package ua.danyazero.obsession.blueprint;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class Hash {

    public static final int ID_LENGTH = 6;

    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz234567";

    private Hash() { }

    public static String id(String text) {
        var bits = firstBytes(digest(text.getBytes(StandardCharsets.UTF_8)));

        var id = new StringBuilder(ID_LENGTH);
        id.append((char) ('a' + Long.remainderUnsigned(bits, 26)));
        bits = Long.divideUnsigned(bits, 26);

        for (int i = 1; i < ID_LENGTH; i++) {
            id.append(ALPHABET.charAt((int) (bits & 31)));
            bits >>>= 5;
        }

        return id.toString();
    }

    public static byte[] digest(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }

    public static String hex(byte[] data) {
        return HexFormat.of().formatHex(digest(data));
    }

    private static long firstBytes(byte[] hash) {
        long bits = 0;
        for (int i = 0; i < 8; i++) bits = (bits << 8) | (hash[i] & 0xFF);

        return bits;
    }
}
