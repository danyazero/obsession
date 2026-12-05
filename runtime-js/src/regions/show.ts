import type { BoundaryRecord } from "../index.ts";
import type { Descriptor } from "../descriptor.ts";
import type { Binder, UnitFunction } from "../bind.ts";
import { effect, Scope, type Dispose } from "../scope.ts";

type Branch = readonly [Descriptor | null, UnitFunction | null];
export function bindShow(
    binder: Binder,
    boundary: BoundaryRecord,
    condition: () => unknown,
    whenTrue: Branch,
    whenFalse: Branch,
): Dispose {
    const boundaries = binder.page.boundaries;
    const scope = new Scope();
    let active: boolean | undefined;
    let stop: Dispose | undefined;

    try {
        scope.add(effect(() => {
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
            if (record !== null) {
                const branch = binder.bind(record, descriptor, fn, null, undefined);
                if (branch !== undefined) stop = scope.add(branch);
            }
        }));
    } catch (error) {
        try {
            scope.dispose();
        } catch (cleanupError) {
            throw new AggregateError([error, cleanupError], "Show setup and cleanup failed");
        }
        throw error;
    }

    return () => scope.dispose();
}
