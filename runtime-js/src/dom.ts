import { addEventListener } from "dom-expressions/src/client.js";
import {during, isChoice} from "./choice.ts";
import {safeUrl} from "./escape.ts";
import type {Dispose} from "./scope.ts";

export { delegateEvents, template } from "dom-expressions/src/client.js";

export type ElementEvent = { key: string | undefined; target: Element };

export function listen(element: Element, name: string, handler: (event: ElementEvent) => void, delegated: boolean): Dispose {
    const node = element as unknown as Record<string, unknown>;
    const key = `$$${name}`;
    const listener = (event: Event) => {
        if (name === "submit") event.preventDefault();
        during(isChoice(event), () => handler({ key: (event as KeyboardEvent).key, target: element }));
    };
    let disposed = false;
    addEventListener(element, name, listener, delegated);
    return () => {
        if (disposed) return;
        disposed = true;
        if (!delegated) {
            element.removeEventListener(name, listener);
        } else if (node[key] === listener) {
            delete node[key];
        }
    };
}

export function fragment(html: string): () => Node[] {
    let content: DocumentFragment | undefined;

    return () => {
        if (content === undefined) {
            const template = document.createElement("template")
            template.innerHTML = html;
            content = template.content;
        }

        return Array.from(content.childNodes, node => node.cloneNode(true));
    }
}

export function text(element: Element, value: unknown) {
    const next = value == null ? "" : String(value);
    const first = element.firstChild;
    if (first !== null && first === element.lastChild && first.nodeType === Node.TEXT_NODE) {
        if ((first as Text).data !== next) (first as Text).data = next;
    } else if (element.textContent !== next) {
        element.textContent = next;
    }
}

export function textBetween(open: Comment, close: Comment): Text {
    const first = open.nextSibling;
    if (first != close && first?.nodeType == Node.TEXT_NODE) return first as Text;

    const node = open.ownerDocument.createTextNode("");
    close.parentNode!.insertBefore(node, close);

    return node;
}

export function data(node: Text, value: unknown) {
    const next = value == null ? "" : String(value);
    if (node.data !== next) node.data = next
}

export function urlProperty(element: Element, name: string, value: unknown) {
    property(element, name, value == null ? value : safeUrl(String(value)))
}

export function property(element: Element, name: string, value: unknown) {
    const node = element as unknown as Record<string, unknown>;
    const current = node[name];
    const next = value == null && typeof current === "string" ? "" : value;
    if (current !== next) node[name] = next;
}

export function styleValue(element: Element, name: string, value: unknown) {
    const style = (element as HTMLElement).style;
    const current = style.getPropertyValue(name);
    if (value == null) {
        if (current !== "") style.removeProperty(name);
        return;
    }

    const next = String(value);
    if (current !== next) style.setProperty(name, next);
}
