package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.generator.FieldAccess;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HeadNode;
import ua.danyazero.obsession.blueprint.expression.LetExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.expression.TextNode;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.generator.markup.ConstantMarkup;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.generator.names.PageFiles;
import ua.danyazero.obsession.plan.Constant;

import java.util.HashMap;
import java.util.Map;

public class JavaPageShell {

    private static final String RUNTIME = "ua.danyazero.obsession.runtime.";

    private final JavaWriter java;
    private final JavaExpressions expressions;
    private final StringBuilder markup = new StringBuilder();
    private final Map<String, String> constants = new HashMap<>();

    JavaPageShell(ClassName name) {
        this.java = new JavaWriter(name);
        this.expressions = new JavaExpressions(java, FieldAccess.DIRECT);
    }

    public static String print(Expression head, ComponentBlueprint page, PageFiles files) {
        if (!page.isPage()) {
            throw new IllegalArgumentException("A page shell is printed for a @Page, but " + page.qualifiedName() + " is not a page");
        }

        var shell = new JavaPageShell(ClassName.page(page.qualifiedName()));
        shell.shell(page);
        shell.render(head, page, files);

        return shell.java.finish();
    }

    private void shell(ComponentBlueprint page) {
        java.implement(RUNTIME + "PageShell");
        java.line("@Override");
        java.open("public void render("
                + java.type(RUNTIME + "PageResponse") + " response, "
                + java.type(RUNTIME + "PageUrls") + " urls, "
                + java.type(RUNTIME + "StateCodec") + " codec, "
                + java.type(RUNTIME + "Dependencies") + " dependencies) throws "
                + java.type("java.io.IOException") + " {"
        );
        java.line("render(new " + java.type(page.qualifiedName()) + "(), response, urls, codec, dependencies);");
        java.close("}");
        java.newLine();
    }

    private void render(Expression head, ComponentBlueprint page, PageFiles files) {
        java.open("public static void render("
                + java.type(page.qualifiedName()) + " self, "
                + java.type(RUNTIME + "PageResponse") + " response, "
                + java.type(RUNTIME + "PageUrls") + " urls, "
                + java.type(RUNTIME + "StateCodec") + " codec, "
                + java.type(RUNTIME + "Dependencies") + " dependencies) throws "
                + java.type("java.io.IOException") + " {"
        );
        java.line("var ctx = new " + java.type(RUNTIME + "RenderContext") + "(response.body(), dependencies);");
        java.line("documentStart(ctx);");
        if (!page.loaders().isEmpty() || head != null) {
            java.open("try {");
            JavaRenderer.loaders(java, page);
            if (head != null) java.line("head(self, ctx);");
            java.reopen("} catch (" + java.type("java.lang.Exception") + " e) {");
            java.line("response.status(500);");
            java.line("ctx.discard();");
            java.line("documentStart(ctx);");
            java.line("assets(ctx, urls);");
            java.line("ctx.flush();");
            java.line("ctx.fail(e, codec);");
            java.line("documentEnd(ctx, urls);");
            java.line("return;");
            java.close("}");
        }
        java.line("assets(ctx, urls);");
        java.line("ctx.flush();");
        java.open("try {");
        java.line(java.type(ClassName.renderer(page.qualifiedName()).qualifiedName()) + ".render(self, ctx, " + java.type(RUNTIME + "Boundary") + ".id(0));");
        java.line("ctx.stateBlock(codec);");
        java.reopen("} catch (" + java.type("java.lang.Exception") + " e) {");
        java.line("ctx.fail(e, codec);");
        java.close("}");
        java.line("documentEnd(ctx, urls);");
        java.close("}");

        documentStart(page);
        if (head != null) head(page, head);
        assets(files);
        documentEnd(files);
    }

    private void documentStart(ComponentBlueprint page) {
        java.newLine();
        java.open("private static void documentStart(" + context() + " ctx) throws " + java.type("java.io.IOException") + " {");
        markup.append("<!DOCTYPE html><html lang=\"");
        ConstantMarkup.escaped(Escape::attribute, page.page().lang(), markup);
        markup.append("\"><head><meta charset=\"utf-8\">");

        var title = page.page().title();
        if (!title.isEmpty()) {
            markup.append("<title>");
            ConstantMarkup.escaped(Escape::text, title, markup);
            markup.append("</title>");
        }
        write();
        java.close("}");
    }

    private void head(ComponentBlueprint page, Expression head) {
        java.newLine();
        java.open("private static void head(" + java.type(page.qualifiedName()) + " self, " + context() + " ctx) throws " + java.type("java.io.IOException") + " {");
        head(head);
        write();
        java.close("}");
    }

    private void assets(PageFiles files) {
        java.newLine();
        java.open("private static void assets(" + context() + " ctx, " + java.type(RUNTIME + "PageUrls") + " urls) throws " + java.type("java.io.IOException") + " {");
        markup.append("<meta name=\"o:actions\"");
        write();
        java.line("ctx.attribute(\"content\", urls.actions());");
        markup.append("><link rel=\"modulepreload\"");
        url("href", files.bundle());
        markup.append("><link rel=\"modulepreload\"");
        url("href", files.runtime());
        if (files.hasStylesheet()) {
            markup.append("><link rel=\"stylesheet\"");
            url("href", files.stylesheet());
        }
        markup.append("></head><body>");
        write();
        java.close("}");
    }

    private void documentEnd(PageFiles files) {
        java.newLine();
        java.open("private static void documentEnd(" + context() + " ctx, " + java.type(RUNTIME + "PageUrls") + " urls) throws " + java.type("java.io.IOException") + " {");
        markup.append("<script type=\"module\"");
        url("src", files.bundle());
        markup.append("></script></body></html>");
        write();
        java.line("ctx.end();");
        java.close("}");
    }

    private String context() {
        return java.type(RUNTIME + "RenderContext");
    }

    private void head(Expression node) {
        switch (node) {
            case null -> { }
            case HeadNode head -> head.children().forEach(this::head);
            case ElementNode element -> element(element);
            case TextNode text -> text(text.value());
            case ConditionExpression condition -> condition(condition);
            case LetExpression let -> let(let);
            case LiteralExpression literal when literal.kind() == LiteralKind.NULL -> { }
            default -> throw new IllegalArgumentException("The head of a page cannot contain " + node.getClass().getSimpleName());
        }
    }

    private void let(LetExpression let) {
        for (var local : let.bindings()) {
            java.line(java.type(local.type()) + " " + JavaExpressions.name(local.name()) + " = " + expressions.print(local.value()) + ";");
        }
        head(let.body());
    }

    private void element(ElementNode element) {
        markup.append('<').append(element.tag());
        for (var attribute : element.attributes()) {
            attribute(attribute);
        }
        markup.append('>');
        if (element.kind() == TagKind.VOID) return;

        element.children().forEach(this::head);
        markup.append("</").append(element.tag()).append('>');
    }

    private void attribute(Attribute attribute) {
        if (Constant.is(attribute.value())) {
            ConstantMarkup.attribute(attribute.htmlName(), attribute.value(), attribute.kind(), markup);
            return;
        }

        write();
        java.line("ctx." + JavaRenderer.method(attribute.kind()) + "(" + JavaWriter.string(attribute.htmlName()) + ", " + expressions.print(attribute.value()) + ");");
    }

    private void text(Expression value) {
        if (Constant.is(value)) {
            ConstantMarkup.text(value, markup);
            return;
        }

        write();
        java.line("ctx.text(" + expressions.print(value) + ");");
    }

    private void condition(ConditionExpression condition) {
        write();
        java.open("if (" + expressions.print(condition.condition()) + ") {");
        head(condition.left());
        write();
        if (!isNull(condition.right())) {
            java.reopen("} else {");
            head(condition.right());
            write();
        }
        java.close("}");
    }

    private void write() {
        if (markup.isEmpty()) return;

        var constant = constants.computeIfAbsent(markup.toString(), text -> java.constant("byte[]", java.type(RUNTIME + "Html")
                + ".bytes(" + JavaWriter.string(text) + ")"));
        java.line("ctx.write(" + constant + ");");
        markup.setLength(0);
    }

    private void url(String attribute, String file) {
        write();
        java.line("ctx.attribute(" + JavaWriter.string(attribute) + ", urls.assets() + " + JavaWriter.string(file) + ");");
    }

    private static boolean isNull(Expression value) {
        return value == null || value instanceof LiteralExpression literal && literal.kind() == LiteralKind.NULL;
    }
}
