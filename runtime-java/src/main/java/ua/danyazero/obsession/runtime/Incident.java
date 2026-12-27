package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.action.ErrorDetails;

import java.util.UUID;

final class Incident {

    private Incident() { }

    static UUID log(System.Logger logger, String source, Exception exception) {
        var id = UUID.randomUUID();
        if (exception instanceof ErrorDetails<?>) {
            logger.log(System.Logger.Level.INFO, source + " ended with " + exception + ", incident " + id);
        } else {
            logger.log(System.Logger.Level.ERROR, source + " failed, incident " + id, exception);
        }

        return id;
    }
}
