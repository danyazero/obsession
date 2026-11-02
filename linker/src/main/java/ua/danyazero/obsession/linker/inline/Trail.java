package ua.danyazero.obsession.linker.inline;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.linker.diagnostics.FrameResolver;

import java.util.*;

public class Trail {

    private final FrameResolver frames;
    private final Deque<Step> steps = new ArrayDeque<>();

    public Trail(FrameResolver frames) {
        this.frames = frames;
    }

    public void enter(String name) {
        steps.push(new Step(name, null));
    }

    public void enter(String name, Position usedAt) {
        steps.push(new Step(name, frames.resolve(current(), usedAt)));
    }

    public void leave() {
        steps.pop();
    }

    public boolean contains(String name) {
        return steps.stream().anyMatch(it -> it.name().equals(name));
    }

    public String current() {
        return steps.peek().name();
    }

    public List<String> pathFrom(String name) {
        var names = steps.stream().map(Step::name).toList();
        var path = new ArrayList<>(names);
        Collections.reverse(path);

        return path.subList(path.indexOf(name), path.size());
    }

    List<Frame> framesAt(Position at) {
        var result = new ArrayList<Frame>();
        result.add(frames.resolve(current(), at));

        for (var step : steps) {
            if (step.usedAt() != null) result.add(step.usedAt());
        }

        return result;
    }

}
