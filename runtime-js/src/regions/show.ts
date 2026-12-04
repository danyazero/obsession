import type { BoundaryRecord } from "../index.ts";
import type { Descriptor } from "../descriptor.ts";
import type { Page } from "../page.ts";
import { effect, own } from "../scope.ts";
import type { UnitFunction } from "../bind.ts";

type Branch = readonly [Descriptor | null, UnitFunction | null];
type BindChild = (record: BoundaryRecord, descriptor: Descriptor, fn: UnitFunction) => void;

export function bindShow(
    page: Page,
    boundary: BoundaryRecord,
    condition: () => unknown,
    whenTrue: Branch,
    whenFalse: Branch,
    bind: BindChild,
): void {
    let active: boolean | undefined;
    let stop: (() => void) | undefined;

    effect(() => {
        const next = !!condition();
        if (next === active) return;

        const [descriptor, fn] = next ? whenTrue : whenFalse;
        const first = active === undefined;
        active = next;
        stop?.();
        stop = undefined;

        if (!first) page.boundaries.clear(boundary);
        if (descriptor === null || fn === null) return;

        const record = first && !page.boundaries.empty(boundary)
            ? boundary
            : page.boundaries.insert(boundary, descriptor);
        if (record !== null) stop = own(() => bind(record, descriptor, fn));
    });
}
