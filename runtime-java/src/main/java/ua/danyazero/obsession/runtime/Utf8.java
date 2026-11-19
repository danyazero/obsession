package ua.danyazero.obsession.runtime;

import java.io.IOException;
import java.io.OutputStream;

final class Utf8 implements Appendable {
    private final OutputStream out;
    private char high;

    Utf8(OutputStream out) {
        this.out = out;
    }

    void write(byte[] bytes) throws IOException {
        lone();
        out.write(bytes);
    }

    @Override
    public Appendable append(CharSequence text) throws IOException {
        return append(text, 0, text.length());
    }

    @Override
    public Appendable append(CharSequence text, int start, int end) throws IOException {
        for (int i = start; i < end; i++) {
            append(text.charAt(i));
        }

        return this;
    }

    @Override
    public Appendable append(char c) throws IOException {
        if (high != 0) {
            if (Character.isLowSurrogate(c)) {
                codePoint(Character.toCodePoint(high, c));
                high = 0;
                return this;
            }
            lone();
        }

        if (Character.isHighSurrogate(c)) high = c;
        else if (Character.isLowSurrogate(c)) out.write('?');
        else codePoint(c);

        return this;
    }

    private void codePoint(int codePoint) throws IOException {
        if (codePoint < 0x80) {
            out.write(codePoint);
        } else if (codePoint < 0x800) {
            out.write(0xC0 | codePoint >> 6);
            out.write(0x80 | codePoint & 0x3F);
        } else if (codePoint < 0x10000) {
            out.write(0xE0 | codePoint >> 12);
            out.write(0x80 | codePoint >> 6 & 0x3F);
            out.write(0x80 | codePoint & 0x3F);
        } else {
            out.write(0xF0 | codePoint >> 18);
            out.write(0x80 | codePoint >> 12 & 0x3F);
            out.write(0x80 | codePoint >> 6 & 0x3F);
            out.write(0x80 | codePoint & 0x3F);
        }

    }

    private void lone() throws IOException {
        if (high == 0) return;

        out.write('?');
        high = 0;
    }
}
