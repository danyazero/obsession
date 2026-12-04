import type { BoundaryRecord } from "./index.ts";
import { index, owner } from "./index.ts";
import type { Descriptor } from "./descriptor.ts";
import { where } from "./descriptor.ts";

export type Report = (message: string, problems: readonly string[]) => void;

export interface ClonedBoundary {
    readonly record: BoundaryRecord;
    readonly nodes: Node[];
}

export class BoundaryDom {
    constructor(private readonly report: Report) {}

    clone(boundary: BoundaryRecord, descriptor: Descriptor): ClonedBoundary | null {
        if (descriptor.template === undefined) {
            this.report(`A unit at ${where(boundary)} stays empty`, ["The descriptor has no template"]);
            return null;
        }

        const created = descriptor.template();
        const nodes = Array.isArray(created) ? created : [created];
        const fragment = boundary.close!.ownerDocument.createDocumentFragment();
        fragment.append(...nodes);
        const record = owner();
        const { problems } = index(fragment, record);
        if (problems.length > 0) this.report(`A unit at ${where(boundary)} has problems in its markup`, problems);
        return { record, nodes };
    }

    insert(boundary: BoundaryRecord, descriptor: Descriptor): BoundaryRecord | null {
        const cloned = this.clone(boundary, descriptor);
        if (cloned === null) return null;
        for (const node of cloned.nodes) boundary.close!.parentNode!.insertBefore(node, boundary.close);
        return cloned.record;
    }

    clear(boundary: BoundaryRecord): void {
        for (
            let node = boundary.open!.nextSibling;
            node !== null && node !== boundary.close;
            node = boundary.open!.nextSibling
        ) node.remove();
    }

    empty(boundary: BoundaryRecord): boolean {
        return boundary.open!.nextSibling === boundary.close;
    }

    nodes(record: BoundaryRecord): Node[] {
        const nodes: Node[] = [];
        for (let node: Node | null = record.open; node !== null; node = node.nextSibling) {
            nodes.push(node);
            if (node === record.close) break;
        }
        return nodes;
    }
}
