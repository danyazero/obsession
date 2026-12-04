import {check, type Descriptor, kind, type State, where} from "./descriptor.ts";
import {type BoundaryRecord, index} from "./index.ts";
import {type Dispose, effect, own} from "./scope.ts";
import {getters, type Props} from "./state.ts";
import {data, textBetween} from "./dom.ts";
import {type ListState, listState} from "./list-state.ts";
import {Page, type HydrationError} from "./page.ts";
import {bindShow} from "./regions/show.ts";
import {bindSlot} from "./regions/slot.ts";
import {bindList} from "./regions/list.ts";

export type {HydrationError} from "./page.ts";

export type UnitFunction = (u: Unit, p: Props, s: State) => void;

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

    const bindChild = (child: BoundaryRecord, descriptor: Descriptor, childFn: UnitFunction) =>
        bind(page, child, descriptor, childFn, null, undefined);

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
            const target = page.boundaries.empty(boundary)
                ? page.boundaries.insert(boundary, child)
                : boundary;
            if (target !== null) bind(page, target, child, fn, props, seeds && (() => seeds));
        },
        list(id, row, fn, source, key, seeds, position = false) {
            if (descriptor.children[id] !== "l") {
                page.report(`${unit} has no list with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                return;
            }

            bindList(page, record.children.get(id)!, row, fn, source, key, seeds, position, bind);
        },
        show(id, condition, whenTrue, trueFn, whenFalse, falseFn) {
            if (descriptor.children[id] !== "s") {
                page.report(`${unit} has no condition with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                return;
            }

            bindShow(page, record.children.get(id)!, condition, [whenTrue, trueFn], [whenFalse, falseFn], bindChild);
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

            bindSlot(page, record.slots.get(n), content, bindChild);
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

