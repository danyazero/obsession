package ua.danyazero.obsession.linker.diagnostics;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class TrailTest {

    @Test
    void current_isTheInnermostUnit() {
        var trail = trail();
        trail.enter("A");
        trail.enter("B", at(5));

        assertEquals("B", trail.current());
    }

    @Test
    void leave_returnsToTheUnitOutside() {
        var trail = trail();
        trail.enter("A");
        trail.enter("B", at(5));
        trail.leave();

        assertEquals("A", trail.current());
    }

    @Test
    void contains_isTrueForEveryUnitOnTheTrail_andOnlyWhileItIsThere() {
        var trail = trail();
        trail.enter("A");
        trail.enter("B", at(5));

        assertTrue(trail.contains("A"));
        assertTrue(trail.contains("B"));
        assertFalse(trail.contains("C"));

        trail.leave();
        assertFalse(trail.contains("B"));
    }

    @Test
    void pathFrom_startsAtTheOutermostUnitWithThatName() {
        var trail = trail();
        trail.enter("A");
        trail.enter("B", at(1));
        trail.enter("C", at(2));

        assertEquals(List.of("A", "B", "C"), trail.pathFrom("A"));
    }

    @Test
    void pathFrom_leavesOutWhatWasEnteredBeforeIt() {
        var trail = trail();
        trail.enter("Home");
        trail.enter("A", at(1));
        trail.enter("B", at(2));

        assertEquals(List.of("A", "B"), trail.pathFrom("A"));
    }

    @Test
    void pathFrom_ofTheInnermostUnit_isItAlone() {
        var trail = trail();
        trail.enter("A");
        trail.enter("B", at(1));

        assertEquals(List.of("B"), trail.pathFrom("B"));
    }

    @Test
    void framesAt_inABoundary_isTheOnePlaceOnly() {
        var trail = trail();
        trail.enter("A");

        assertEquals(List.of(frame("A", 7)), trail.framesAt(at(7)));
    }

    @Test
    void framesAt_inAPlacedUnit_addsEveryPlaceItWasPlacedFrom_innermostFirst() {
        var trail = trail();
        trail.enter("A");
        trail.enter("B", at(5));
        trail.enter("C", at(6));

        assertEquals(List.of(frame("C", 9), frame("B", 6), frame("A", 5)), trail.framesAt(at(9)));
    }

    @Test
    void enterPlaced_recordsThePlaceInTheUnitThatUsesIt() {
        var trail = trail();
        trail.enter("Home");
        trail.enter("Badge", at(5));

        assertEquals(List.of(frame("Badge", 1), frame("Home", 5)), trail.framesAt(at(1)));
    }

    @Test
    void framesAt_afterLeave_forgetsThePlaceItWasPlacedFrom() {
        var trail = trail();
        trail.enter("A");
        trail.enter("B", at(5));
        trail.leave();

        assertEquals(List.of(frame("A", 2)), trail.framesAt(at(2)));
    }

    @Test
    void siblingsPlacedOneAfterAnother_doNotSeeEachOther() {
        var trail = trail();
        trail.enter("Home");
        trail.enter("First", at(1));
        trail.leave();
        trail.enter("Second", at(2));

        assertEquals(List.of(frame("Second", 3), frame("Home", 2)), trail.framesAt(at(3)));
        assertFalse(trail.contains("First"));
    }

    @Test
    void sameUnitMayBeEnteredAgain_afterItWasLeft() {
        var trail = trail();
        trail.enter("Home");
        trail.enter("Badge", at(1));
        trail.leave();
        trail.enter("Badge", at(2));

        assertEquals(List.of(frame("Badge", 4), frame("Home", 2)), trail.framesAt(at(4)));
    }

    private static Trail trail() {
        return new Trail((unit, position) -> new Frame(unit, unit + ".java", position));
    }

    private static Frame frame(String unit, int line) {
        return new Frame(unit, unit + ".java", at(line));
    }

    private static Position at(int line) {
        return new Position(line, 1);
    }
}
