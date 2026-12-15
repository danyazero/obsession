package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ActionRequestTest {

    private static final Arguments NONE = new Arguments() {
        @Override
        public <T> T get(String key, Type type) {
            throw new InvalidRequestException("The request has no argument " + key);
        }
    };

    @Test
    void requestWithoutRuns_isInvalid() {
        assertThrows(InvalidRequestException.class, () -> new ActionRequest(List.of()));
        assertThrows(InvalidRequestException.class, () -> new ActionRequest(null));
    }

    @Test
    void runWithoutActionOrArguments_isInvalid() {
        assertThrows(InvalidRequestException.class, () -> new ActionRequest.Run(null, NONE));
        assertThrows(InvalidRequestException.class, () -> new ActionRequest.Run("", NONE));
        assertThrows(InvalidRequestException.class, () -> new ActionRequest.Run("add", null));
    }

    @Test
    void runs_keepTheirOrder_andCannotBeChanged() {
        var runs = new ArrayList<>(List.of(new ActionRequest.Run("add", NONE), new ActionRequest.Run("add.2", NONE)));
        var request = new ActionRequest(runs);
        runs.clear();

        assertEquals(List.of("add", "add.2"), request.runs().stream().map(ActionRequest.Run::action).toList());
        assertThrows(UnsupportedOperationException.class, () -> request.runs().clear());
    }
}
