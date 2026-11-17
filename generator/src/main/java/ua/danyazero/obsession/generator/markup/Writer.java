package ua.danyazero.obsession.generator.markup;

import java.io.IOException;

public interface Writer {
    void write(CharSequence value, Appendable out) throws IOException;
}
