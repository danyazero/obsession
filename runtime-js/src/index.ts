
export type Sigil = "$" | "&";

export interface BoundaryRecord {
    readonly sigil: Sigil | null;
    readonly hash: string;
    readonly effective: string;
    readonly id: number | null;
    readonly key: string | null;
    readonly ref: number | null;
    readonly slot: number | null;
    readonly parent: BoundaryRecord | null;
    readonly open: Comment | null;
    close: Comment | null;
    readonly el: Element[];
    readonly children: Map<number, BoundaryRecord>;
    readonly slots: Map<number, BoundaryRecord>;
    readonly items: BoundaryRecord[];
    readonly errors: string[];
    row: BoundaryRecord | null;
}

export interface Index {
    readonly top: BoundaryRecord;
    readonly problems: string[];
}

type Opening = {
    sigil: Sigil;
    hash: string;
    id: number | null;
    key: string | null;
    ref: number | null;
    slot: number | null;
    errors: string[];
}

const CLOSE = "close";

export function owner(): BoundaryRecord {
    return record(null, "", "", null, null, null, null, null, null, []);
}

export function index(root: Node, top: BoundaryRecord = owner()): Index {
    const problems: string[] = [];
    const stack: BoundaryRecord[] = [top];
    const visit = (node: Node) => {
        if (node.nodeType === Node.COMMENT_NODE) {
            comment(node as Comment, stack, problems);
        } else if (node.nodeType === Node.ELEMENT_NODE) {
            element(node as Element, stack[stack.length - 1], problems);
        }
    }

    visit(root);
    const document = root.ownerDocument ?? (root as Document);
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_COMMENT);
    for (let node = walker.nextNode(); node !== null; node = walker.nextNode()) {
        visit(node);
    }

    for (let i = stack.length - 1; i > 0; i--) {
        problem(stack[i], `The boundary ${describe(stack[i])} has no close`, problems);
    }

    return { top, problems }
}

function comment(node: Comment, stack: BoundaryRecord[], problems: string[]) {
    const opening = parse(node.data);
    if (opening === null) return;
    
    const top = stack[stack.length - 1];
    if (opening === CLOSE) {
        if (stack.length === 1) {
            problem(top, "An extra close of a boundary", problems);
            return;
        }
        const closed = stack.pop()!;
        closed.close = node;
        if (closed.row !== null) closed.row.close = node;
        return;
    }

    const { sigil, hash, id, key, ref, slot, errors } = opening;
    const place = sigil === "&" && hash === "" && slot !== null;
    const effective = !place && (sigil === "&" || hash !== "") ? hash : top.effective;
    const parent = sigil === "$" || place ? top : nearest(stack, hash);
    const boundary = record(sigil, hash, effective, id, key, ref, slot, parent, node, []);
    for (const error of errors) {
        problem(boundary, error, problems);
    }

    if (key !== null && hash !== "") {
        boundary.row = record(sigil, "", top.effective, null, key, null, null, top, node, []);
    }

    if (place) {
        if (top.slots.has(slot)) {
            problem(top, `More than one slot has the same id ${slot}`, problems);
        } else {
            top.slots.set(slot, boundary);
        }
    } else if (parent === null) {
        problem(boundary, `No boundary above the slot ${describe(boundary)} has the hash '${hash}'`, problems)
    } else {
        attach(parent, boundary, problems);
    }
    stack.push(boundary);
}

function element(node: Element, top: BoundaryRecord, problems: string[]) {
    const value = node.getAttribute("o:id");
    if (value === null) return;

    const address = number(value);
    if (address === null) {
        problem(top, `The element <${node.localName}> has the o:id '${value}', which is not a number`, problems);
    } else if (top.el[address] !== undefined) {
        problem(top, `More than one element has the same o:id ${address}`, problems);
    } else {
        top.el[address] = node;
    }
}

function parse(data: string): Opening | typeof CLOSE | null{
    const sigil = data[0];
    if (sigil === "/") return CLOSE;
    if (sigil !== "$" && sigil !== "&") return null;

    const [hash, ...fields] = data.slice(1).split(" ");
    const opening: Opening = { sigil, hash, id: null, key: null, ref: null, slot: null, errors: [] };
    for (const field of fields) {
        const equals = field.indexOf("=");
        if (equals < 0) continue;

        const name = field.slice(0, equals);
        const value = field.slice(equals + 1);
        switch (name) {
            case "id":
                opening.id = numberField(name, value, opening.errors);
                break;
            case "ref":
                opening.ref = numberField(name, value, opening.errors);
                break;
            case "s":
                opening.slot = numberField(name, value, opening.errors);
                break;
            case "k":
                opening.key = value;
                break;
        }
    }

    return opening;
}

function attach(parent: BoundaryRecord, boundary: BoundaryRecord, problems: string[]) {
    if (boundary.key !== null) {
        parent.items.push(boundary);
        return;
    }
    if (boundary.id === null) {
        problem(boundary, `The boundary ${describe(boundary)} has no id and no key`, problems);;
        return;
    }
    if (parent.children.has(boundary.id)) {
        problem(parent, `More than one child has the same boundary id ${boundary.id}`, problems)
        return;
    }

    parent.children.set(boundary.id, boundary);
}

function nearest(stack: BoundaryRecord[], hash: string) {
    if (hash === "") return null;

    for (let i = stack.length - 1; i >= 0; i--) {
        if (stack[i].effective === hash) return stack[i];
        if (stack[i].row?.effective === hash) return stack[i].row;
    }

    return null;
}

function numberField(name: string, value: string, errors: string[]) {
    const result = number(value);
    if (result === null) {
        errors.push(`The field ${name} has the value '${value}', which is not a number`);
    }

    return result;
}

function number(value: string) {
    const result = Number(value);
    return /^(0|[1-9][0-9]*)$/.test(value) && Number.isSafeInteger(result) ? result : null;
}

function describe(boundary: BoundaryRecord) {
    return boundary.open == null ? "of the page" : `<!--${boundary.open.data}-->`;
}

function problem(boundary: BoundaryRecord, message: string, problems: string[]) {
    boundary.errors.push(message);
    problems.push(message);
}

function record(
    sigil: Sigil | null,
    hash: string,
    effective: string,
    id: number | null,
    key: string | null,
    ref: number | null,
    slot: number | null,
    parent: BoundaryRecord | null,
    open: Comment | null,
    errors: string[]
): BoundaryRecord {
    return { sigil, hash, effective, id, key, ref, slot, parent, open, close: null, el: [], children: new Map(), slots: new Map(), items: [], errors, row: null };
}