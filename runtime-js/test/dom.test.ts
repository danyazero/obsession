// @vitest-environment happy-dom
import { beforeEach, describe, expect, test, vi } from "vitest";
import {
    data,
    delegateEvents, fragment,
    listen,
    property,
    styleValue,
    template,
    text,
    textBetween,
    urlProperty
} from "../src/dom.ts";
import {Scope} from "../src/scope.ts";

function element<T extends Element>(html: string): T {
    document.body.innerHTML = html;

    return document.body.firstElementChild as T;
}

function writes(node: Node, change: () => void): number {
    const observer = new MutationObserver(() => {});
    observer.observe(node, { subtree: true, childList: true, characterData: true, attributes: true });
    change();
    const count = observer.takeRecords().length;
    observer.disconnect();

    return count;
}

describe("events", () => {
    beforeEach(() => {
        delegateEvents(["click"]);
    });

    test("gives a delegated event to the handler of an ancestor of the target", () => {
        const button = element<HTMLButtonElement>(`<button><span>n=0</span></button>`);
        const handler = vi.fn();

        listen(button, "click", handler, true);
        button.querySelector("span")!.click();

        expect(handler).toHaveBeenCalledOnce();
        expect(handler.mock.calls[0][0].target).toBe(button);
    });

    test("gives each handler its own element as the target", () => {
        const div = element<HTMLDivElement>(`<div><button><span></span></button></div>`);
        const button = div.firstElementChild!;
        const targets: Element[] = [];

        listen(div, "click", event => targets.push(event.target), true);
        listen(button, "click", event => targets.push(event.target), true);
        button.querySelector("span")!.click();

        expect(targets).toEqual([button, div]);
    });

    test("gives the key of a keyboard event", () => {
        const input = element<HTMLInputElement>(`<input>`);
        const handler = vi.fn();
        delegateEvents(["keyup"]);

        listen(input, "keyup", handler, true);
        input.dispatchEvent(new KeyboardEvent("keyup", { key: "Enter", bubbles: true }));

        expect(handler).toHaveBeenCalledWith({ key: "Enter", target: input });
    });

    test("attaches an event that is not delegated to the element", () => {
        const input = element<HTMLInputElement>(`<input>`);
        const handler = vi.fn();

        listen(input, "focus", handler, false);
        input.dispatchEvent(new Event("focus"));

        expect(handler).toHaveBeenCalledOnce();
    });

    test("keeps the page when a form has a handler of submit", () => {
        const form = element<HTMLFormElement>(`<form></form>`);
        const handler = vi.fn();
        delegateEvents(["submit"]);

        listen(form, "submit", handler, true);
        const submit = new Event("submit", { bubbles: true, cancelable: true });
        form.dispatchEvent(submit);

        expect(handler).toHaveBeenCalledOnce();
        expect(submit.defaultPrevented).toBe(true);
    });

    test("keeps the default action of another event", () => {
        const input = element<HTMLInputElement>(`<input type="checkbox">`);
        delegateEvents(["click"]);

        listen(input, "click", () => {}, true);
        input.click();

        expect(input.checked).toBe(true);
    });

    test("removes the handlers of a scope when the scope stops", () => {
        const div = element<HTMLDivElement>(`<div><input></div>`);
        const click = vi.fn();
        const focus = vi.fn();
        const scope = new Scope();
        scope.add(listen(div, "click", click, true));
        scope.add(listen(div.firstElementChild!, "focus", focus, false));

        scope.dispose();
        div.click();
        div.firstElementChild!.dispatchEvent(new Event("focus"));

        expect(click).not.toHaveBeenCalled();
        expect(focus).not.toHaveBeenCalled();
    });

    test("keeps a delegated handler that a later one put in place of the stopped one", () => {
        const div = element<HTMLDivElement>(`<div></div>`);
        const later = vi.fn();
        const scope = new Scope();
        scope.add(listen(div, "click", vi.fn(), true));
        listen(div, "click", later, true);

        scope.dispose();
        div.click();

        expect(later).toHaveBeenCalledOnce();
    });

    test("does not restore a stopped delegated handler after the replacement stops", () => {
        const div = element<HTMLDivElement>(`<div></div>`);
        const earlier = vi.fn();
        const later = vi.fn();
        const scope = new Scope();
        scope.add(listen(div, "click", earlier, true));
        const stopLater = listen(div, "click", later, true);

        scope.dispose();
        stopLater();
        div.click();

        expect(earlier).not.toHaveBeenCalled();
        expect(later).not.toHaveBeenCalled();
    });
});

describe("text", () => {
    test.each([
        ["a string", "n=1", "n=1"],
        ["a number", 3, "3"],
        ["a boolean", true, "true"],
        ["null", null, ""],
        ["an empty string", "", ""],
    ])("writes %s as the text of the element", (_, value, expected) => {
        const p = element<HTMLParagraphElement>(`<p>old</p>`);

        text(p, value);

        expect(p.textContent).toBe(expected);
    });

    test("changes the data of the text node and keeps the node", () => {
        const p = element<HTMLParagraphElement>(`<p>n=0</p>`);
        const node = p.firstChild;

        text(p, "n=1");

        expect(p.firstChild).toBe(node);
        expect(p.textContent).toBe("n=1");
    });

    test.each([
        ["the same text", `<p>n=0</p>`, "n=0"],
        ["an empty text", `<p></p>`, ""],
    ])("does not write %s that the element already holds", (_, html, value) => {
        const p = element<HTMLParagraphElement>(html);

        expect(writes(p, () => text(p, value))).toBe(0);
    });
});

describe("text between comments", () => {
    function pair(html: string): [Comment, Comment] {
        document.body.innerHTML = html;
        const comments = [...document.body.childNodes].filter((node) => node.nodeType === Node.COMMENT_NODE) as Comment[];

        return [comments[0], comments[1]];
    }

    test("is the text node that the server wrote", () => {
        const [open, close] = pair(`<!--$ id=0-->n=3<!--/-->`);

        expect(textBetween(open, close)).toBe(open.nextSibling);
    });

    test("is a new empty text node when the server wrote no text, and the markup does not change", () => {
        const [open, close] = pair(`<!--$ id=0--><!--/-->`);

        const node = textBetween(open, close);

        expect(open.nextSibling).toBe(node);
        expect(node.nextSibling).toBe(close);
        expect(document.body.innerHTML).toBe(`<!--$ id=0--><!--/-->`);
    });

    test.each([
        ["a string", "n=4", "n=4"],
        ["a number", 4, "4"],
        ["null", null, ""],
        ["undefined", undefined, ""],
    ])("gets %s as its data", (_, value, expected) => {
        const [open, close] = pair(`<!--$ id=0-->n=3<!--/-->`);

        data(textBetween(open, close), value);

        expect(document.body.innerHTML).toBe(`<!--$ id=0-->${expected}<!--/-->`);
    });

    test("does not write the data that the node already holds", () => {
        const [open, close] = pair(`<!--$ id=0-->n=3<!--/-->`);
        const node = textBetween(open, close);

        expect(writes(document.body, () => data(node, "n=3"))).toBe(0);
    });
});

describe("property", () => {
    test.each([
        ["value", `<input value="a">`, "b", "b"],
        ["value", `<input value="a">`, null, ""],
        ["className", `<p class="a"></p>`, "b c", "b c"],
        ["disabled", `<button></button>`, true, true],
        ["checked", `<input type="checkbox" checked>`, false, false],
    ])("writes the property %s", (name, html, value, expected) => {
        const node = element(html) as unknown as Record<string, unknown>;

        property(node as unknown as Element, name, value);

        expect(node[name]).toBe(expected);
    });

    test("does not write a value that the element already holds", () => {
        const input = element<HTMLInputElement>(`<input>`);
        const set = vi.fn();
        Object.defineProperty(input, "value", { get: () => "a", set, configurable: true });

        property(input, "value", "a");

        expect(set).not.toHaveBeenCalled();
    });
});

describe("style value", () => {
    test("writes a custom property", () => {
        const div = element<HTMLDivElement>(`<div></div>`);

        styleValue(div, "--size", "2px");

        expect(div.style.getPropertyValue("--size")).toBe("2px");
    });

    test("removes the property for null", () => {
        const div = element<HTMLDivElement>(`<div style="--size: 2px"></div>`);

        styleValue(div, "--size", null);

        expect(div.style.getPropertyValue("--size")).toBe("");
    });

    test.each([
        ["the same value", `<div style="--size: 2px"></div>`, "2px"],
        ["null for a property that is not there", `<div></div>`, null],
    ])("does not write %s", (_, html, value) => {
        const div = element<HTMLDivElement>(html);
        const set = vi.spyOn(div.style, "setProperty");
        const remove = vi.spyOn(div.style, "removeProperty");

        styleValue(div, "--size", value);

        expect(set).not.toHaveBeenCalled();
        expect(remove).not.toHaveBeenCalled();
    });
});

describe("URL property", () => {
    test.each([
        ["/tasks?id=1", "/tasks?id=1"],
        ["javascript:alert(1)", "about:invalid"],
        [null, ""],
    ])("writes %s as %s", (value, expected) => {
        const a = element<HTMLAnchorElement>(`<a href="/old"></a>`);

        urlProperty(a, "href", value);

        expect(a.getAttribute("href")).toBe(expected);
    });
});

describe("template", () => {
    test("gives a new copy of its one root element at each call", () => {
        const create = template(`<li o:id="0"><!--$ id=0--><!--/--></li>`);

        const first = create() as Element;
        const second = create() as Element;

        expect(first.outerHTML).toBe(`<li o:id="0"><!--$ id=0--><!--/--></li>`);
        expect(second).not.toBe(first);
    });
});

describe("fragment", () => {
    test("gives a new array of copies of all its nodes at each call", () => {
        const create = fragment(`<p>a</p>text<!--$ id=0--><!--/-->`);

        const first = create();
        const second = create();

        expect(first.map((node) => node.nodeType)).toEqual([Node.ELEMENT_NODE, Node.TEXT_NODE, Node.COMMENT_NODE, Node.COMMENT_NODE]);
        expect((first[0] as Element).outerHTML).toBe("<p>a</p>");
        expect(second).not.toBe(first);
        expect(second[0]).not.toBe(first[0]);
    });

    test("parses the HTML one time", () => {
        const create = fragment(`<p>a</p>`);
        create();
        const parse = vi.spyOn(document, "createElement");

        create();

        expect(parse).not.toHaveBeenCalled();
        parse.mockRestore();
    });
});
