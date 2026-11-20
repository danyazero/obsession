package ua.danyazero.obsession.generator.js;

import java.util.List;

public class RuntimeNames {

    public static final String START_BATCH = "startBatch";
    public static final String END_BATCH = "endBatch";
    public static final String FORMAT_DOUBLE = "formatDouble";
    public static final String SET_VALUE = "setValue";
    public static final String PRE_STEP = "preStep";
    public static final String POST_STEP = "postStep";
    public static final String QUERY = "query";
    public static final String WHERE = "where";
    public static final String SORTED_BY = "sortedBy";
    public static final String REVERSED = "reversed";

    public static final List<String> ALL = List.of(
            START_BATCH, END_BATCH, FORMAT_DOUBLE, SET_VALUE,
            PRE_STEP, POST_STEP, QUERY, WHERE, SORTED_BY, REVERSED
    );

    private RuntimeNames() { }
}
