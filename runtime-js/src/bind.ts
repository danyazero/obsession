import {check, descriptor, type Descriptor, kind, type State, where} from "./descriptor.ts";
import {type BoundaryRecord, index, owner} from "./index.ts";
import {type Dispose, effect, own} from "./owner.ts";
import {getters, type Props, StateBlock} from "./state.ts";
import {data, textBetween} from "./dom.ts";
import {describe} from "vitest";

export type UnitFunction = (u: Unit, p: Props, s: State) => void;

type Branch = [Descriptor | null, UnitFunction | null];

export type Content =
    | { readonly from: BoundaryRecord; readonly id: number; readonly descriptor: Descriptor; readonly fn: UnitFunction }
    | { readonly from: BoundaryRecord; readonly id: number; readonly value: () => unknown }

export interface Unit {
    readonly el: readonly Element[];

    text(id: number, value: () => unknown): void;

    show(id: number, condition: () => unknown,
         whenTrue: Descriptor | null, trueFn: UnitFunction | null,
         whenFalse: Descriptor | null, falseFn: UnitFunction | null): void;

    component(id: number, descriptor: Descriptor, fn: UnitFunction, props?: Props, seeds?: State): void;

    content(id: number, descriptor: Descriptor, fn: UnitFunction): Content | null;

    textContent(id: number, value: () => unknown): Content | null;

    slot(n: number, content: Content | null | undefined): void
}

export interface HydrationError {
    readonly message: string;
    readonly problems: readonly string[];
}

export interface StartOptions {
    readonly root?: Node;
    readonly onError?: (error: HydrationError) => void;
}

const running = new WeakSet<Node>();

export function start(descriptor: Descriptor, fn: UnitFunction, options: StartOptions = {}): Dispose {
    const root = options.root ?? document.body;
    const page = new Page(root.ownerDocument ?? (root as Document), options.onError);
    if (running.has(root)) {
        page.report("The page is not started again", ["The runtime already runs on this root. Call the dispose of the first start before a new start"]);
        return () => {
        };
    }

    const {top, problems} = index(root);
    if (problems.length > 0) {
        page.report("The markup of the page has problems", problems);
    }

    const record = top.children.get(0);
    if (record === undefined) {
        page.report("The page stays static", ["There is no root boundary with the id 0"]);
        return () => {
        };
    }

    const problem = kind(record, "c");
    if (problem !== null) {
        page.report("The page stays static", [problem]);
        return () => {
        };
    }

    running.add(root);
    let stop: Dispose;
    try {
        stop = own(() => bind(page, record, descriptor, fn, null, undefined));
    } catch (e) {
        running.delete(root);
        page.report("The page stays static, because its binding failed", [String(e)]);
        return () => {
        };
    }

    return () => {
        running.delete(root);
        stop();
    };
}

function show(page: Page, boundary: BoundaryRecord, condition: () => unknown, whenTrue: Branch, whenFalse: Branch) {
    let active: boolean | undefined;
    let stop: Dispose | undefined;

    effect(() => {
        const next = !!condition();
        if (next == active) return;

        const [descriptor, fn] = next ? whenTrue : whenFalse;
        const first = active === undefined;
        active = next;
        stop?.();
        stop = undefined;

        if (!first) clear(boundary);
        if (descriptor === null || fn === null) return;

        const record = first && !empty(boundary) ? boundary : create(page, boundary, descriptor);
        if (record !== null) stop = own(() => bind(page, record, descriptor, fn, null, undefined))
    })
}

function create(page: Page, boundary: BoundaryRecord, descriptor: Descriptor) {
    if (descriptor.template === undefined) {
        page.report(`The component or a branch of the condition at ${where(boundary)} stays empty`, ["The descriptor has no template"])
        return null;
    }

    const created = descriptor.template();
    const nodes = boundary.close!.ownerDocument.createDocumentFragment();
    nodes.append(...(Array.isArray(created) ? created : [created]));
    const record = owner();
    const {problems} = index(nodes, record);
    boundary.close!.parentNode!.insertBefore(nodes, boundary.close);
    if (problems.length > 0) {
        page.report(`The component or a branch of the condition at ${where(boundary)} has problems in its markup`, problems);
    }

    return record;
}

function slot(page: Page, place: BoundaryRecord | undefined, content: Content) {
    const boundary = place ?? content.from.children.get(content.id);
    if (boundary === undefined || boundary.close === null) {
        page.report(`The slot content with the id ${content.id} at ${where(content.from)} has no place`, [
            "The wrapper has no empty pair for it, and the server did not write it"
        ])
        return;
    }

    if ("value" in content) {
        const node = textBetween(boundary.open!, boundary.close);
        effect(() => data(node, content.value()));
        return;
    }

    const record = place === undefined ? boundary : create(page, place, content.descriptor);
    if (record !== null) bind(page, record, content.descriptor, content.fn, null, undefined);
}

function clear(boundary: BoundaryRecord) {
    for (
        let node = boundary.open!.nextSibling;
        node !== null && node !== boundary.close;
        node = boundary.open!.nextSibling
    ) {
        node.remove();
    }
}

function empty(boundary: BoundaryRecord) {
    return boundary.open!.nextSibling === boundary.close;
}

function bind(page: Page, record: BoundaryRecord, descriptor: Descriptor, fn: UnitFunction, given: Props | null, seeds: State | undefined) {
    const unit = `The unit ${fn.name || "(anonymous)"} at ${where(record)}`;
    const problems = check(record, descriptor);
    if (problems.length > 0) {
        page.report(`${unit} stays static`, problems);
        return;
    }

    let state: State;
    try {
        state = descriptor.init?.(seeds ?? {}) ?? {};
    } catch (e) {
        page.report(`${unit} stays static, because its init failed`, [String(e)]);
        return;
    }

    let props = given ?? {};
    if (record.ref !== null) {
        const saved = page.state.record(record.ref);
        if (saved === null) return;

        if (saved === undefined) {
            console.warn(`${unit} uses the default values, because the state block has no record ${record.ref}`);
        } else {
            state = {...state, ...saved.s};
            props = given ?? getters(saved.p ?? {});
        }
    }

    const u: Unit = {
        el: record.el,
        component(id, child, fn, props = {}, seeds) {
            if (descriptor.children[id] !== "c") {
                page.report(`${unit} has no component with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                return;
            }

            const boundary = record.children.get(id)!;
            const target = empty(boundary) ? create(page, boundary, child) : boundary;
            if (target !== null) bind(page, target, child, fn, props, seeds);
        },
        show(id, condition, whenTrue, trueFn, whenFalse, falseFn) {
            if (descriptor.children[id] !== "s") {
                page.report(`${unit} has no condition with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                return;
            }

            show(page, record.children.get(id)!, condition, [whenTrue, trueFn], [whenFalse, falseFn]);
        },
        content(id, descriptor, fn) {
            if (!hasContent(id)) return null;

            return Object.freeze({from: record, id, descriptor, fn})
        },
        textContent(id, value) {
            if (!hasContent(id)) return null;

            return Object.freeze({from: record, id, value})
        },
        slot(n, content) {
            if (content === null) return;
            if (content === undefined) {
                page.report(`${unit} has no content for the slot with the id ${n}`, ["The caller did not give the content to the wrapper"]);
                return;
            }

            slot(page, record.slots.get(n), content);
        },
        text(id, value) {
            if (descriptor.children[id] !== "t") {
                page.report(`${unit} has no dynamic text with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                return;
            }

            const boundary = record.children.get(id)!;
            const node = textBetween(boundary.open!, boundary.close!);
            effect(() => data(node, value()))
        }
    };

    function hasContent(id: number) {
        if (descriptor.children[id] === "o") return true;

        page.report(`${unit} has no slot content with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
        return false;
    }

    try {
        own(() => fn(u, props, state));
    } catch (e) {
        page.report(`${unit} stays static, because its function failed`, [String(e)]);
    }
}

class Page {
    readonly state: StateBlock;

    constructor(document: Document, private readonly onError?: (error: HydrationError) => void) {
        this.state = new StateBlock(document, (message, problems) => this.report(message, problems));
    }

    report(message: string, problems: readonly string[]) {
        console.error([message, ...problems].join("\n  "));
        try {
            this.onError?.({message, problems});
        } catch (e) {
            console.error("The onError handler failed", e);
        }
    }
}
