package ua.danyazero.obsession.analyzer.lowering;

enum Call {
    LIST_OF,
    HELPER,
    CLIENT_FUNCTION,
    ISOMORPHIC_FUNCTION,
    OWN_ACCESSOR,
    STATUS,
    CATCH_PARAMETER,
    SERVER,
    LIST_STEP,
    LIST_READ,
    LIST_CHANGE,
    EDIT_STEP,
    REF_READ,
    REF_ACTION,
    QUERY_DATA,
    QUERY_REFETCH,
    WIDGET_READ,
    WIDGET_CALL,
    RECORD_ACCESSOR,
    STANDARD,
    CALLBACK,
    OTHER
}
