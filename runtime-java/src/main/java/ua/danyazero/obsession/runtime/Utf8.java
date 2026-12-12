package ua.danyazero.obsession.runtime;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

final class Utf8 implements Appendable {
    private static final int CAPACITY = 8192;

    private final OutputStream out;
    private byte[] buffer = new byte[CAPACITY];
    private int size;
    private char high;
    private IOException failure;

    Utf8(OutputStream out) {
        this.out = out;
    }

    void write(byte[] bytes) {
        write(bytes, 0, bytes.length);
    }

    void write(byte[] bytes, int offset, int length) {
        lone();
        copy(bytes, offset, length);
    }

    void write(byte b) {
        lone();
        reserve(1);
        buffer[size++] = b;
    }

    void handOver() throws IOException {
        if (size == 0) return;

        try {
            out.write(buffer, 0, size);
        } catch (IOException e) {
            failure = e;
            throw e;
        }
        size = 0;
    }

    void discard() {
        size = 0;
        high = 0;
    }

    void flush() throws IOException {
        handOver();
        try {
            out.flush();
        } catch (IOException e) {
            failure = e;
            throw e;
        }
    }

    IOException failure() {
        return failure;
    }

    @Override
    public Appendable append(CharSequence text) {
        return append(text, 0, text.length());
    }

    @Override
    public Appendable append(CharSequence text, int start, int end) {
        for (int i = start; i < end; i++) {
            append(text.charAt(i));
        }

        return this;
    }

    @Override
    public Appendable append(char c) {
        if (high != 0) {
            if (Character.isLowSurrogate(c)) {
                codePoint(Character.toCodePoint(high, c));
                high = 0;
                return this;
            }
            lone();
        }

        if (Character.isHighSurrogate(c)) high = c;
        else if (Character.isLowSurrogate(c)) codePoint('?');
        else codePoint(c);

        return this;
    }

    private void codePoint(int codePoint) {
        reserve(4);
        if (codePoint < 0x80) {
            buffer[size++] = (byte) codePoint;
        } else if (codePoint < 0x800) {
            buffer[size++] = (byte) (0xC0 | codePoint >> 6);
            buffer[size++] = (byte) (0x80 | codePoint & 0x3F);
        } else if (codePoint < 0x10000) {
            buffer[size++] = (byte) (0xE0 | codePoint >> 12);
            buffer[size++] = (byte) (0x80 | codePoint >> 6 & 0x3F);
            buffer[size++] = (byte) (0x80 | codePoint & 0x3F);
        } else {
            buffer[size++] = (byte) (0xF0 | codePoint >> 18);
            buffer[size++] = (byte) (0x80 | codePoint >> 12 & 0x3F);
            buffer[size++] = (byte) (0x80 | codePoint >> 6 & 0x3F);
            buffer[size++] = (byte) (0x80 | codePoint & 0x3F);
        }
    }

    private void lone() {
        if (high == 0) return;

        high = 0;
        codePoint('?');
    }

    private void copy(byte[] bytes, int offset, int length) {
        reserve(length);
        System.arraycopy(bytes, offset, buffer, size, length);
        size += length;
    }

    private void reserve(int bytes) {
        if (size + bytes <= buffer.length) return;

        buffer = Arrays.copyOf(buffer, Math.max(buffer.length * 2, size + bytes));
    }
}
