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
    public static final String SIGNAL = "signal";
    public static final String EFFECT = "effect";
    public static final String DESCRIPTOR = "descriptor";
    public static final String LISTEN = "listen";
    public static final String TEXT = "text";
    public static final String PROPERTY = "property";
    public static final String STYLE_VALUE = "styleValue";
    public static final String DELEGATE_EVENTS = "delegateEvents";
    public static final String START = "start";

    public static final List<String> ALL = List.of(
            START_BATCH, END_BATCH, FORMAT_DOUBLE, SET_VALUE,
            PRE_STEP, POST_STEP, QUERY, WHERE, SORTED_BY, REVERSED,
            SIGNAL, EFFECT, DESCRIPTOR, LISTEN, TEXT, PROPERTY, STYLE_VALUE,
            DELEGATE_EVENTS, START
    );

    private RuntimeNames() { }
}
