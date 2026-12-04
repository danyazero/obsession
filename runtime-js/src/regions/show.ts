import type { BoundaryRecord } from "../index.ts";
import type { Descriptor } from "../descriptor.ts";
import type { Binder, UnitFunction } from "../bind.ts";
import { effect } from "../scope.ts";

type Branch = readonly [Descriptor | null, UnitFunction | null];
export function bindShow(
    binder: Binder,
    boundary: BoundaryRecord,
    condition: () => unknown,
    whenTrue: Branch,
    whenFalse: Branch,
): void {
    const boundaries = binder.page.boundaries;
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

        if (!first) boundaries.clear(boundary);
        if (descriptor === null || fn === null) return;

        const record = first && !boundaries.empty(boundary)
            ? boundary
            : boundaries.insert(boundary, descriptor);
        if (record !== null) stop = binder.bind(record, descriptor, fn, null, undefined);
    });
}
