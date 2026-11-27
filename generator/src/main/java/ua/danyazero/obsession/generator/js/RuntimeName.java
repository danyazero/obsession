package ua.danyazero.obsession.generator.js;

public enum RuntimeName {
    START_BATCH("startBatch"),
    END_BATCH("endBatch"),
    FORMAT_DOUBLE("formatDouble"),
    SET_VALUE("setValue"),
    PRE_STEP("preStep"),
    POST_STEP("postStep"),
    QUERY("query"),
    WHERE("where"),
    SORTED_BY("sortedBy"),
    REVERSED("reversed"),
    SIGNAL("signal"),
    EFFECT("effect"),
    DESCRIPTOR("descriptor"),
    TEMPLATE("template"),
    FRAGMENT("fragment"),
    LISTEN("listen"),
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
