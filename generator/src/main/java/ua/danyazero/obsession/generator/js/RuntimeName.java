package ua.danyazero.obsession.generator.js;

public enum RuntimeName {
    START_BATCH("startBatch"),
    CAUGHT("caught"),
    NON_NULL("nonNull"),
    CALL("call"),
    RUN("run"),
    END_BATCH("endBatch"),
    FORMAT_DOUBLE("formatDouble"),
    FORMAT_FLOAT("formatFloat"),
    INT_DIVIDE("intDivide"),
    INT_REMAINDER("intRemainder"),
    TO_INT("toInt"),
    TO_LONG("toLong"),
    PARSE_BYTE("parseByte"),
    PARSE_SHORT("parseShort"),
    PARSE_INT("parseInt"),
    PARSE_LONG("parseLong"),
    PARSE_FLOAT("parseFloat"),
    PARSE_DOUBLE("parseDouble"),
    SUBSTRING("substring"),
    TRIM("trim"),
    STRIP("strip"),
    IS_BLANK("isBlank"),
    EQUALS_IGNORE_CASE("equalsIgnoreCase"),
    SET_VALUE("setValue"),
    PRE_STEP("preStep"),
    POST_STEP("postStep"),
    PRE_INT_STEP("preIntStep"),
    POST_INT_STEP("postIntStep"),
    PRE_FLOAT_STEP("preFloatStep"),
    POST_FLOAT_STEP("postFloatStep"),
    QUERY("query"),
    WHERE("where"),
    SORTED_BY("sortedBy"),
    REVERSED("reversed"),
    SUM_OF_INT("sumOfInt"),
    SUM_OF_DOUBLE("sumOfDouble"),
    FIELD("field"),
    STATE_OWNER("stateOwner"),
    ITEM_PLACE("itemPlace"),
    SIGNAL("signal"),
    DESCRIPTOR("descriptor"),
    TEMPLATE("template"),
    FRAGMENT("fragment"),
    TEXT("text"),
    PROPERTY("property"),
    URL_PROPERTY("urlProperty"),
    STYLE_VALUE("styleValue"),
    DELEGATE_EVENTS("delegateEvents"),
    START("start");

    private final String export;

    private RuntimeName(String export) { this.export = export; }

    public String export() {
        return export;
    }
}
