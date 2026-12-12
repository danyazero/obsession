package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.generator.markup.MarkupBuilder;
import ua.danyazero.obsession.generator.markup.Static;
import ua.danyazero.obsession.generator.markup.Writer;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.generator.names.PageFiles;
import ua.danyazero.obsession.plan.UnitPlan;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

public class JavaPageShell {

    private static final String RUNTIME = "ua.danyazero.obsession.runtime.";

    private final JavaWriter java;

    JavaPageShell(ClassName name) {
        this.java = new JavaWriter(name);
    }

    public static String print(UnitPlan head, ComponentBlueprint page, PageFiles files) {
        if (!page.isPage()) {
            throw new IllegalArgumentException("A page shell is printed for a @Page, but " + page.qualifiedName() + " is not a page");
        }

        var shell = new JavaPageShell(ClassName.page(page.qualifiedName()));
        shell.shell(page);
        shell.render(page, head, files);

        return shell.java.finish();
    }

    private void shell(ComponentBlueprint page) {
      java.implement(RUNTIME + "PageShell");
      java.line("@Override");
      java.open("public void render("
              + java.type("java.io.OutputStream") + " out, "
              + "String assets, "
              + java.type(RUNTIME + "StateCodec") + " codec, "
              + java.type(RUNTIME + "Dependencies") + " dependencies) throws "
              + java.type("java.io.IOException") + " {"
      );
      java.line("render(new " + java.type(page.qualifiedName()) + "(), out, assets, codec, dependencies);");
      java.close("}");
      java.newLine();
    }

    private void render(ComponentBlueprint page, UnitPlan head, PageFiles files) {
        var context = java.type(RUNTIME + "RenderContext");
        java.open("public static void render("
                + java.type(page.qualifiedName()) + " self, "
                + java.type("java.io.OutputStream") + " out, "
                + "String assets, "
                + java.type(RUNTIME + "StateCodec") + " codec, "
                + java.type(RUNTIME + "Dependencies") + " dependencies) throws "
                + java.type("java.io.IOException") + " {"
        );
        java.line("var ctx = new " + context + "(out, dependencies);");
        write(documentStart(page) + customHead(page, head) + "<link rel=\"modulepreload\"");
        url("href", files.bundle());
        write("><link rel=\"modulepreload\"");
        url("href", files.runtime());
        if (files.hasStylesheet()) {
            write("><link rel=\"stylesheet\"");
            url("href", files.stylesheet());
        }
        write("></head><body>");
        java.line("ctx.flush();");

        java.open("try {");
        java.line(java.type(ClassName.renderer(page.qualifiedName()).qualifiedName()) + ".render(self, ctx, " + java.type(RUNTIME + "Boundary") + ".id(0));");
        java.line("ctx.stateBlock(codec);");
        java.reopen("} catch (" + java.type("java.lang.Exception") + " e) {");
        java.line("ctx.fail(e, codec);");
        java.close("}");

        write("<script type=\"module\"");
        url("src", files.bundle());
        write("></script></body></html>");
        java.line("ctx.end();");

        java.close("}");
    }

    private static String documentStart(ComponentBlueprint page) {
        var head = new StringBuilder("<!DOCTYPE html><html lang=\"");
        escaped(Escape::attribute, page.page().lang(), head);
        head.append("\"><head><meta charset=\"utf-8\"><title>");
        escaped(Escape::text, page.page().title(), head);

        return head.append("</title>").toString();
    }

    private static String customHead(ComponentBlueprint page, UnitPlan head) {

        var name = page.page().head();
        var owner = head == null ? null : head.owner();
        if (!Objects.equals(name, owner)) {
            throw new IllegalArgumentException("The head component of " + page.qualifiedName() + " is " + name + ", but the plan is of " + owner);
        }
        if (head == null) return "";

        var markup = new StringBuilder();
        for (var op : MarkupBuilder.build(head).ops()) {
            if (!(op instanceof Static(String text))) {
                throw new IllegalArgumentException("The head component " + name + " of " + page.qualifiedName() + " can only give constant markup, but its markup has a " + op.getClass().getSimpleName() + " operation");
            }

            markup.append(text);
        }

        return markup.toString();
    }

    private void write(String markup) {
        var constant = java.constant("byte[]", java.type(RUNTIME + "Html")
                + ".bytes(" + JavaWriter.string(markup) + ")");
        java.line("ctx.write(" + constant + ");");
    }

    private void url(String attribute, String file) {
        java.line("ctx.attribute(" + JavaWriter.string(attribute) + ", assets + " + JavaWriter.string(file) + ");");
    }

    private static void escaped(Writer writer, String value, StringBuilder out) {
        try {
            writer.write(value, out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
