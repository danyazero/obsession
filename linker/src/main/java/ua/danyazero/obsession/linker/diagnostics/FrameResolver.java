package ua.danyazero.obsession.linker.diagnostics;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;

public interface FrameResolver {
    Frame resolve(String unit, Position at);
}
