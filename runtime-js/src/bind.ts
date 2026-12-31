import {check, type Descriptor, type State, where} from "./descriptor.ts";
import type {BoundaryRecord} from "./index.ts";
import {computed, type Dispose, effect, Scope, untracked} from "./scope.ts";
import {type Constants, getters, type Props, type SavedQuery} from "./state.ts";
import {data, type ElementEvent, listen, textBetween} from "./dom.ts";
import {type ListState, listState} from "./list-state.ts";
import type {Page} from "./page.ts";
import {bindShow} from "./regions/show.ts";
import {bindSlot} from "./regions/slot.ts";
import {bindList} from "./regions/list.ts";
import {Queue, queued, type Queued} from "./queue.ts";
import {type Inputs, type QueryOptions, ServerQuery} from "./server-query.ts";
import {bindWidget, type WidgetFunction, WidgetRef} from "./widget.ts";

export type {HandlerError, HydrationError, PageError, QueryError, WidgetError} from "./page.ts";

export type UnitFunction = (u: Unit, p: Props, s: State) => void;

export type Content =
    | { readonly from: BoundaryRecord; readonly id: number; readonly descriptor: Descriptor; readonly fn: UnitFunction }
    | { readonly from: BoundaryRecord; readonly id: number; readonly value: () => unknown }

export interface Item {
    readonly value: () => unknown;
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

export interface Unit extends Constants {
    readonly el: readonly Element[];

    readonly row: Contents | null

    effect(fn: () => void): void;

    computed<T>(fn: () => T): () => T;

    listen(element: Element, name: string, handler: (event: ElementEvent) => void, delegated: boolean): void;

    queue(): Queued;

    query(name: string, hash: string, action: string, inputs: Inputs, options?: QueryOptions): ServerQuery;

    listState<T>(first: readonly T[] | null | undefined): ListState<T>;

    widget(): WidgetRef;

    mount(element: Element, fn: WidgetFunction, args: () => readonly unknown[], ref?: WidgetRef): void;

    list(id: number, descriptor: Descriptor, fn: UnitFunction,
         source: () => readonly unknown[], key: (item: any) => unknown, seeds?: (item: Item) => State, position?: boolean): void;

    text(id: number, value: () => unknown): void;

    show(id: number, condition: () => unknown,
         whenTrue: Descriptor | null, trueFn: UnitFunction | null,
         whenFalse: Descriptor | null, falseFn: UnitFunction | null): void;

    component(id: number, descriptor: Descriptor, fn: UnitFunction, props?: Props, seeds?: State): void;

    content(id: number, descriptor: Descriptor, fn: UnitFunction): Content | null;

    textContent(id: number, value: () => unknown): Content | null;

    slot(n: number, content: Content | null | undefined): void
}

export class Binder {
    constructor(readonly page: Page) {}

    bind(record: BoundaryRecord, descriptor: Descriptor, fn: UnitFunction,
         given: Props | null, seeds: (() => State) | undefined, row?: BoundaryRecord): Dispose | undefined {
        const page = this.page;
        const unit = `The unit ${fn.name || "(anonymous)"} at ${where(record)}`;
        const problems = check(record, descriptor);
        if (problems.length > 0) {
            page.report(`${unit} stays static`, problems);
            return;
        }

        let state: State;
        try {
            state = descriptor.init?.(seeds?.() ?? {}, page.state) ?? {};
        } catch (e) {
            page.report(`${unit} stays static, because its init failed`, [String(e)]);
            return;
        }

        let props = given ?? {};
        let queries: Readonly<Record<string, SavedQuery>> = {};
        if (record.ref !== null) {
            const saved = page.state.record(record.ref);
            if (saved === null) return;

            if (saved === undefined) {
                console.warn(`${unit} uses the default values, because the state block has no record ${record.ref}`);
            } else {
                state = {...state, ...saved.s};
                props = given ?? getters(saved.p ?? {});
                queries = saved.q ?? {};
            }
        }

        const scope = new Scope();
        const u: Unit = {
            el: record.el,
            row: row === undefined ? null : {
                content: (id, descriptor, fn) => Object.freeze({from: row, id, descriptor, fn}),
                textContent: (id, value) => Object.freeze({from: row, id, value}),
            },
            constant: (key) => page.state.constant(key),
            listState,
            widget: () => new WidgetRef(),
            mount: (element, fn, args, ref = new WidgetRef()) => bindWidget(scope, page, element, fn, args, ref),
            effect: (fn) => {
                scope.add(effect(fn));
            },
            computed: (fn) => computed(scope, fn),
            listen: (element, name, handler, delegated) => {
                scope.add(listen(element, name, handler, delegated));
            },
            queue: () => {
                const queue = new Queue();
                scope.add(() => queue.stop());
                return queued(queue, page);
            },
            query: (name, hash, action, inputs, options = {}) =>
                new ServerQuery({name, hash, action, inputs}, options, queries[name], page, scope),
            component: (id, child, fn, props = {}, seeds) => {
                if (descriptor.children[id] !== "c") {
                    page.report(`${unit} has no component with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                    return;
                }

                const boundary = record.children.get(id)!;
                const target = page.boundaries.empty(boundary)
                    ? page.boundaries.insert(boundary, child)
                    : boundary;
                if (target !== null) {
                    const stop = this.bind(target, child, fn, props, seeds && (() => seeds));
                    if (stop !== undefined) scope.add(stop);
                }
            },
            list: (id, row, fn, source, key, seeds, position = false) => {
                if (descriptor.children[id] !== "l") {
                    page.report(`${unit} has no list with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                    return;
                }

                scope.add(bindList(this, record.children.get(id)!, row, fn, source, key, seeds, position));
            },
            show: (id, condition, whenTrue, trueFn, whenFalse, falseFn) => {
                if (descriptor.children[id] !== "s") {
                    page.report(`${unit} has no condition with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                    return;
                }

                scope.add(bindShow(this, record.children.get(id)!, condition, [whenTrue, trueFn], [whenFalse, falseFn]));
            },
            content(id, descriptor, fn) {
                if (!hasContent(id)) return null;

                return Object.freeze({from: record, id, descriptor, fn})
            },
            textContent(id, value) {
                if (!hasContent(id)) return null;

                return Object.freeze({from: record, id, value})
            },
            slot: (n, content) => {
                if (content === null) return;
                if (content === undefined) {
                    page.report(`${unit} has no content for the slot with the id ${n}`, ["The caller did not give the content to the wrapper"]);
                    return;
                }

                const stop = bindSlot(this, record.slots.get(n), content);
                if (stop !== undefined) scope.add(stop);
            },
            text(id, value) {
                if (descriptor.children[id] !== "t") {
                    page.report(`${unit} has no dynamic text with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
                    return;
                }

                const boundary = record.children.get(id)!;
                const node = textBetween(boundary.open!, boundary.close!);
                scope.add(effect(() => data(node, value())));
            }
        };

        function hasContent(id: number) {
            if (descriptor.children[id] === "o") return true;

            page.report(`${unit} has no slot content with the id ${id}`, [`The descriptor has the children '${descriptor.children}'`]);
            return false;
        }

        try {
            untracked(() => fn(u, props, state));
            return () => scope.dispose();
        } catch (e) {
            try {
                scope.dispose();
            } catch (cleanupError) {
                page.report(`${unit} cleanup failed`, [String(cleanupError)]);
            }
            page.report(`${unit} stays static, because its function failed`, [String(e)]);
            return undefined;
        }
    }
}

