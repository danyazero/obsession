import { check, type Descriptor, kind, type State, where } from "./descriptor.ts";
import { type BoundaryRecord, index } from "./index.ts";
import {type Dispose, effect, own} from "./owner.ts";
import { getters, type Props, StateBlock } from "./state.ts";
import {data, textBetween} from "./dom.ts";

export type UnitFunction = (u: Unit, p: Props, s: State) => void;

export interface Unit {
    readonly el: readonly Element[];
    text(id: number, value: () => unknown): void;
    component(id: number, descriptor: Descriptor, fn: UnitFunction, props?: Props, seeds?: State): void;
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
        return () => {};
    }

    const { top, problems } = index(root);
    if (problems.length > 0) {
        page.report("The markup of the page has problems", problems);
    }

    const record = top.children.get(0);
    if (record === undefined) {
        page.report("The page stays static", ["There is no root boundary with the id 0"]);
        return () => {};
    }

    const problem = kind(record, "c");
    if (problem !== null) {
        page.report("The page stays static", [problem]);
        return () => {};
    }

    running.add(root);
    let stop: Dispose;
    try {
        stop = own(() => bind(page, record, descriptor, fn, null, undefined));
    } catch (e) {
        running.delete(root);
        page.report("The page stays static, because its binding failed", [String(e)]);
        return () => {};
    }

    return () => {
        running.delete(root);
        stop();
    };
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
            state = { ...state, ...saved.s };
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

            bind(page, record.children.get(id)!, child, fn, props, seeds);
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
            this.onError?.({ message, problems });
        } catch (e) {
            console.error("The onError handler failed", e);
        }
    }
}
