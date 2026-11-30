package ua.danyazero.obsession.spring;

import ua.danyazero.obsession.runtime.PageIndex;
import ua.danyazero.obsession.runtime.PageShell;

public record Page(
        String index,
        PageIndex.Entry entry,
        PageShell shell
) { }