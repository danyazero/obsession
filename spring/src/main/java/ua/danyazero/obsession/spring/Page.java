package ua.danyazero.obsession.spring;

import ua.danyazero.obsession.runtime.PageEntry;
import ua.danyazero.obsession.runtime.PageShell;

public record Page(
        String index,
        PageEntry entry,
        PageShell shell
) { }