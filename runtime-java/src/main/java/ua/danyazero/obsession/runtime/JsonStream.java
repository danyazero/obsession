package ua.danyazero.obsession.runtime;

import java.io.OutputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.util.Objects;

final class JsonStream extends OutputStream {
    private static final byte[] LESS_THAN = Html.bytes("\\u003c");
    private static final VarHandle LONGS = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);
    private static final long EIGHT_LESS_THAN = 0x3C3C3C3C3C3C3C3CL;
    private static final long EIGHT_ONES = 0x0101010101010101L;
    private static final long EIGHT_HIGH_BITS = 0x8080808080808080L;

    private final Utf8 out;

    JsonStream(Utf8 out) {
        this.out = out;
    }

    @Override
    public void write(int b) {
        if (b == '<') out.write(LESS_THAN);
        else out.write((byte) b);
    }

    @Override
    public void write(byte[] bytes, int offset, int length) {
        Objects.checkFromIndexSize(offset, length, bytes.length);
        int start = offset;
        int end = offset + length;
        int i = offset;
        while (i < end) {
            if (i + Long.BYTES <= end && !hasLessThan((long) LONGS.get(bytes, i))) {
                i += Long.BYTES;
                continue;
            }
            if (bytes[i] == '<') {
                out.write(bytes, start, i - start);
                out.write(LESS_THAN);
                start = i + 1;
            }
            i++;
        }
        out.write(bytes, start, end - start);
    }

    private static boolean hasLessThan(long eight) {
        long x = eight ^ EIGHT_LESS_THAN;
        return ((x - EIGHT_ONES) & ~x & EIGHT_HIGH_BITS) != 0;
    }
}
