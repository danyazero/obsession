import {endBatch, signal, startBatch} from "alien-signals";
import reconcileArrays from "dom-expressions/src/reconcile.js";
import {check, type Descriptor, kind, type State, where} from "./descriptor.ts";
import {type BoundaryRecord, index, owner} from "./index.ts";
import {type Dispose, effect, own} from "./owner.ts";
import {getters, type Props, StateBlock} from "./state.ts";
import {data, textBetween} from "./dom.ts";
import {Keys} from "./escape.ts";
import type {Signal} from "./signals.ts";
import {type ListState, listState, ownerOf} from "./list-state.ts";

export type UnitFunction = (u: Unit, p: Props, s: State) => void;

type Branch = [Descriptor | null, UnitFunction | null];

export type Content =
    | { readonly from: BoundaryRecord; readonly id: number; readonly descriptor: Descriptor; readonly fn: UnitFunction }
    | { readonly from: BoundaryRecord; readonly id: number; readonly value: () => unknown }

export interface Item {
    readonly value: () => unknown;
    readonly pending: () => boolean;
    readonly error: () => unknown;
    readonly index?: () => number;
    readonly first?: () => boolean;
    readonly last?: () => boolean;

    patch(changes: object): void;

    replace(value: unknown): void;

    remove(): void;
}

interface Row {
    readonly value: Signal<unknown>;
    readonly position: { index: Signal<number>, first: Signal<boolean>, last: Signal<boolean> } | null;
    readonly nodes: Node[];
    readonly stop: Dispose;
}

export interface Contents {
    content(id: number, descriptor: Descriptor, fn: UnitFunction): Content;

    textContent(id: number, value: () => unknown): Content;
}

export interface Unit {
    readonly el: readonly Element[];

    readonly row: Contents | null

    listState<T>(first: readonly T[] | null | undefined): ListState<T>;

    list(id: number, descriptor: Descriptor, fn: UnitFunction,
         source: () => readonly unknown[] | null | undefined, key: (item: any) => unknown, seeds?: (item: Item) => State, position?: boolean): void;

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

function list(page: Page, boundary: BoundaryRecord, descriptor: Descriptor, fn: UnitFunction,
              source: () => readonly unknown[] | null | undefined, key: (item: any) => unknown, seeds: ((item: Item) => State) | undefined, position: boolean) {
    let server: Map<string, BoundaryRecord> | null = new Map(boundary.items.map((item) => [item.key!, item]));
    let nodes = boundary.items.flatMap(between);
    let rows = new Map<string, Row>();
    let owner: ListState<unknown> | undefined;

    const edit = (current: unknown, change: (items: unknown[], at: number) => void) => {
        if (owner === undefined) throw new Error("The row cannot change its list, because the list is not a list state");

        const items = [...owner()];
        const at = items.indexOf(current);
        if (at < 0) throw new Error("The row cannot change its list, because its item is not in the list");

        change(items, at);
        owner(items);
    };
    const keep = (current: unknown, next: unknown) => {
        if (String(key(next)) !== String(key(current))) {
            throw new Error(`A change of the item must not change its key '${key(current)}'`);
        }

        return next;
    };

    const make = (k: string, first: unknown, i: number, size: number): Row | null => {
        const found = server?.get(k);
        const created = found === undefined ? clone(page, boundary, descriptor, "A row of the list") : {record: found, nodes: between(found)};
        if (created === null) return null;

        const value = signal(first);
        const place = position ? {index: signal(i), first: signal(i === 0), last: signal(i === size - 1)} : null;
        const item: Item = Object.freeze({
            value: () => value(),
            pending: () => false,
            error: () => null,
            patch: (changes: object) => edit(value(), (items, at) => {
                items[at] = keep(items[at], {...(items[at] as object), ...changes});
            }),
            replace: (next: unknown) => edit(value(), (items, at) => {
                items[at] = keep(items[at], next);
            }),
            remove: () => edit(value(), (items, at) => {
                items.splice(at, 1);
            }),
            ...(place === null ? {} : {index: () => place.index(), first: () => place.first(), last: () => place.last()}),
        });
        const stop = own(() => bind(page, created.record, descriptor, fn, item, seeds && (() => seeds(item)), rowOf(created.record)));

        return {value, position: place, nodes: created.nodes, stop};
    };

    effect(() => {
        const items = source() ?? [];
        owner = ownerOf(items);
        const keys = new Keys();
        const next = new Map<string, Row>();
        startBatch();
        try {
            items.forEach((value, i) => {
                const k = keys.next(key(value));
                let row = rows.get(k);
                if (row === undefined) {
                    row = make(k, value, i, items.length) ?? undefined;
                } else {
                    row.value(value);
                    row.position?.index(i);
                    row.position?.first(i === 0);
                    row.position?.last(i === items.length - 1);
                }
                if (row !== undefined) next.set(k, row);
            });
        } finally {
            endBatch();
        }

        for (const [k, row] of rows) {
            if (!next.has(k)) row.stop();
        }
        const after = [...next.values()].flatMap((row) => row.nodes);
        arrange(boundary, nodes, after);
        server = null;
        nodes = after;
        rows = next;
    });
}

function rowOf(record: BoundaryRecord) {
    return record.row ?? owner();
}

function arrange(boundary: BoundaryRecord, before: Node[], after: Node[]) {
    if (before.length === 0) {
        for (const node of after) boundary.close!.parentNode!.insertBefore(node, boundary.close);
    } else if (after.length === 0) {
        for (const node of before) node.parentNode?.removeChild(node);
    } else {
        reconcileArrays(boundary.close!.parentNode!, before, after);
    }
}

function between(record: BoundaryRecord): Node[] {
    const nodes: Node[] = [];
    for (let node: Node | null = record.open; node !== null; node = node.nextSibling) {
        nodes.push(node);
        if (node === record.close) break;
    }

    return nodes;
}

function create(page: Page, boundary: BoundaryRecord, descriptor: Descriptor) {
    const created = clone(page, boundary, descriptor, "The component or a branch of the condition");
    if (created === null) return null;

    for (const node of created.nodes) boundary.close!.parentNode!.insertBefore(node, boundary.close);
    return created.record;
}

function clone(page: Page, boundary: BoundaryRecord, descriptor: Descriptor, what: string) {
    if (descriptor.template === undefined) {
        page.report(`${what} at ${where(boundary)} stays empty`, ["The descriptor has no template"])
        return null;
    }

    const created = descriptor.template();
    const nodes = Array.isArray(created) ? created : [created];
    const fragment = boundary.close!.ownerDocument.createDocumentFragment();
    fragment.append(...nodes);
    const record = owner();
    const {problems} = index(fragment, record);
    if (problems.length > 0) {
        page.report(`${what} at ${where(boundary)} has problems in its markup`, problems);
    }

    return {record, nodes};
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

function bind(page: Page, record: BoundaryRecord, descriptor: Descriptor, fn: UnitFunction, given: Props | null, seeds: (() => State) | undefined, row?: BoundaryRecord) {
    const unit = `The unit ${fn.name || "(anonymous)"} at ${where(record)}`;
    const problems = check(record, descriptor);
    if (problems.length > 0) {
        page.report(`${unit} stays static`, problems);
        return;
    }

    let state: State;
    try {
        state = descriptor.init?.(seeds?.() ?? {}) ?? {};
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
        row: row === undefined ? null : {
            content: (id, descriptor, fn) => Object.freeze({from: row, id, descriptor, fn}),
            textContent: (id, value) => Object.freeze({from: row, id, value}),
        },
        listState,
        component(id, child, fn, props = {}, seeds) {
            if (descriptor.children[id] !== "c") {
                page.report(`${unit} has no component with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                return;
            }

            const boundary = record.children.get(id)!;
            const target = empty(boundary) ? create(page, boundary, child) : boundary;
            if (target !== null) bind(page, target, child, fn, props, seeds && (() => seeds));
        },
        list(id, row, fn, source, key, seeds, position = false) {
            if (descriptor.children[id] !== "l") {
                page.report(`${unit} has no list with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                return;
            }

            list(page, record.children.get(id)!, row, fn, source, key, seeds, position);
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
