import type { BoundaryRecord } from "./index.ts";
import type { Constants } from "./state.ts";

export type State = Record<string, any>;

export type Kind = "c" | "l" | "s" | "t" | "o";

export interface Descriptor {
    readonly elements: number;
    readonly children: string;
    readonly template?: () => Node | Node[];
    readonly init?: (seeds: State, constants: Constants) => State;
}

export function descriptor(elements: number, children: string, template?: () => Node | Node[], init?: (seeds: State, constants: Constants) => State): Descriptor {
    return Object.freeze({ elements, children, template, init });
}

export function check(record: BoundaryRecord, descriptor: Descriptor): string[] {
    const shape = validate(descriptor);
    if (shape.length > 0) return shape;

    const problems = [...record.errors];
    for (let n = 0; n < descriptor.elements; n++) {
        if (record.el[n] === undefined) problems.push(`There is no element with the o:id ${n}`);
    }
    for (const key of Object.keys(record.el)) {
        if (Number(key) >= descriptor.elements) problems.push(`The element with the o:id ${key} is not in the descriptor`);
    }

    ([...descriptor.children] as Kind[]).forEach((expected, id) => {
        const child = record.children.get(id);
        if (child === undefined && expected === "o") {
            return;
        } else if (child === undefined) {
            problems.push(`There is no child boundary with the id ${id}`);
        } else if (child.close === null) {
            problems.push(`The child boundary ${where(child)} has no close`);
        } else {
            const problem = kind(child, expected);
            if (problem !== null) problems.push(problem);
        }
    });
    for (const id of record.children.keys()) {
        if (id >= descriptor.children.length) problems.push(`The child boundary with the id ${id} is not in the descriptor`);
    }

    return problems;
}

export function kind(record: BoundaryRecord, expected: Kind): string | null {
    let found: boolean;
    switch (expected) {
        case "c":
            found = record.sigil === "$" && record.hash !== "";
            break;
        case "l":
        case "s":
        case "t":
            found = record.sigil === "$" && record.hash === "";
            break;
        case "o":
            found = record.sigil === "&";
            break;
    }

    if (!found) return `The child boundary ${where(record)} is not ${KINDS[expected]}`;
    if (expected === "t" && !text(record)) return `The text boundary ${where(record)} holds more than one text node`;
    return null;
}

export function where(record: BoundaryRecord): string {
    return record.open === null ? "the page" : `<!--${record.open.data}-->`;
}

function validate(descriptor: Descriptor): string[] {
    const problems: string[] = [];
    if (!Number.isSafeInteger(descriptor.elements) || descriptor.elements < 0) {
        problems.push(`The descriptor has the number of elements ${descriptor.elements}, which is not a safe integer that is 0 or more`);
    }
    if (typeof descriptor.children !== "string" || !/^[clsto]*$/.test(descriptor.children)) {
        problems.push(`The descriptor has the children '${descriptor.children}', which are not only the kinds c, l, s, t and o`);
    }
    if (descriptor.template !== undefined && typeof descriptor.template !== "function") {
        problems.push("The template of the descriptor is not a function");
    }
    if (descriptor.init !== undefined && typeof descriptor.init !== "function") {
        problems.push("The init of the descriptor is not a function");
    }

    return problems;
}

function text(record: BoundaryRecord): boolean {
    const first = record.open!.nextSibling;
    return first === record.close || (first?.nodeType === Node.TEXT_NODE && first.nextSibling === record.close);
}

const KINDS: Record<Kind, string> = {
    c: "a component",
    l: "a list",
    s: "a condition",
    t: "a dynamic text",
    o: "a slot content",
};
