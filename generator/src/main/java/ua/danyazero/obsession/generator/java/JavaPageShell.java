package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.generator.markup.Writer;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.generator.names.PageFiles;

import java.io.IOException;
import java.io.UncheckedIOException;

public class JavaPageShell {

    private static final String RUNTIME = "ua.danyazero.obsession.runtime.";

    private final JavaWriter java;

    JavaPageShell(ClassName name) {
        this.java = new JavaWriter(name);
    }

    public static String print(ComponentBlueprint page, PageFiles files) {
        if (!page.isPage()) {
            throw new IllegalArgumentException("A page shell is printed for a @Page, but " + page.qualifiedName() + " is not a page");
        }

        var shell = new JavaPageShell(ClassName.page(page.qualifiedName()));
        shell.render(page, files);

        return shell.java.finish();
    }

    private void render(ComponentBlueprint page, PageFiles files) {
        var context = java.type(RUNTIME + "RenderContext");
        java.open("public static void render("
                + java.type(page.qualifiedName()) + " self, "
                + java.type("java.io.OutputStream") + " out, "
                + "String assets, "
                + java.type(RUNTIME + "StateCodec") + " codec) throws "
                + java.type("java.io.IOException") + " {"
        );
        java.line("var ctx = new " + context + "(out);");
        write(head(page) + "<link rel=\"modulepreload\"");
        url("href", files.bundle());
        write("><link rel=\"modulepreload\"");
        url("href", files.runtime());
        if (files.hasStylesheet()) {
            write("><link rel=\"stylesheet\"");
            url("href", files.stylesheet());
        }
        write("></head><body>");
        java.line("out.flush();");

        java.line(java.type(ClassName.renderer(page.qualifiedName()).qualifiedName()) + ".render(self, ctx, " + java.type(RUNTIME + "Boundary") + ".id(0));");
        java.line("ctx.stateBlock(codec);");

        write("<script type=\"module\"");
        url("src", files.bundle());
        write("></script></body></html>");

        java.close("}");
    }

    private void url(String attribute, String file) {
        java.line("ctx.attribute(" + JavaWriter.string(attribute) + ", assets + " + JavaWriter.string(file) + ");");
    }

    private static String head(ComponentBlueprint page) {
        var head = new StringBuilder("<!DOCTYPE html><html lang=\"");
        escaped(Escape::attribute, page.page().lang(), head);
        head.append("\"><head><meta charset=\"utf-8\"><title>");
        escaped(Escape::text, page.page().title(), head);

        return head.append("</title>").toString();
    }

    private void write(String markup) {
        var constant = java.constant("byte[]", java.type(RUNTIME + "Html")
                + ".bytes(" + JavaWriter.string(markup) + ")");
        java.line("ctx.write(" + constant + ");");
    }

    private static void escaped(Writer writer, String value, StringBuilder out) {
        try {
            writer.write(value, out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
