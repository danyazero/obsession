import { endBatch, signal, startBatch } from "alien-signals";
import reconcileArrays from "dom-expressions/src/reconcile.js";
import type { BoundaryRecord } from "../index.ts";
import { owner } from "../index.ts";
import { type Descriptor, type State, where } from "../descriptor.ts";
import type { Binder, Item, UnitFunction } from "../bind.ts";
import { Scope, type Dispose } from "../scope.ts";
import type { Signal } from "../signals.ts";
import type { Props } from "../state.ts";
import { Keys } from "../escape.ts";
import { effect } from "../scope.ts";
import { ownerOf, positionIn, type ListOwner } from "../list-state.ts";
import { nonNull } from "../errors.ts";

interface Row {
    readonly value: Signal<unknown>;
    readonly position: { index: Signal<number>; first: Signal<boolean>; last: Signal<boolean> } | null;
    nodes: Node[];
    stop: Dispose;
    index: number;
    key: unknown;
    left: boolean;
}

const noop: Dispose = () => {};

export function bindList(
    binder: Binder,
    boundary: BoundaryRecord,
    descriptor: Descriptor,
    fn: UnitFunction,
    source: () => readonly unknown[],
    key: (item: any) => unknown,
    seeds: ((item: Item) => State) | undefined,
    position: boolean,
): Dispose {
    const boundaries = binder.page.boundaries;
    let server: Map<string, BoundaryRecord> | null = new Map(boundary.items.map((item) => [item.key!, item]));
    let nodes = boundary.items.flatMap((item) => boundaries.nodes(item));
    let rows = new Map<string, Row>();
    const scope = new Scope();
    let shown: readonly unknown[] = [];
    let listOwner: ListOwner<unknown> | undefined;
    const leaving = new Set<Row>();

    const edit = (row: Row, change: (items: unknown[], at: number) => void) => {
        if (row.left) return;
        if (listOwner === undefined) {
            binder.page.report(`A row of the list at ${where(boundary)} cannot change its list`, [
                "The list is not a list state, so the change has no place to go",
                "Keep the list in a @State field, or take it from a field of the item of a Ref",
            ]);
            return;
        }
        const current = listOwner();
        if (current === null) return;
        const items = [...current];
        const at = positionIn(shown, row.index);
        if (at < 0 || at >= items.length || !Object.is(items[at], row.value())) return;
        change(items, at);
        listOwner(items);
    };
    const put = (row: Row, items: unknown[], at: number, next: unknown) => {
        if (String(key(next)) !== String(row.key)) leaving.add(row);
        items[at] = next;
    };

    const make = (k: string, first: unknown, i: number, size: number): Row | null => {
        const found = server?.get(k);
        const created = found === undefined
            ? boundaries.clone(boundary, descriptor)
            : { record: found, nodes: boundaries.nodes(found) };
        if (created === null) return null;

        const place = position
            ? { index: signal(i), first: signal(i === 0), last: signal(i === size - 1) }
            : null;
        const row: Row = { value: signal(first), position: place, nodes: created.nodes, stop: noop, index: i, key: key(first), left: false };
        const item: Item = Object.freeze({
            value: () => row.value(),
            patch: (changes: object) => edit(row, (items, at) => {
                put(row, items, at, { ...(items[at] as object), ...changes });
            }),
            replace: (next: unknown) => {
                const value = nonNull(next);
                edit(row, (items, at) => {
                    put(row, items, at, value);
                });
            },
            remove: () => edit(row, (items, at) => {
                leaving.add(row);
                items.splice(at, 1);
            }),
            ...(place === null ? {} : {
                index: () => place.index(),
                first: () => place.first(),
                last: () => place.last(),
            }),
        });
        const stop = binder.bind(created.record, descriptor, fn, item as unknown as Props,
            seeds === undefined ? undefined : () => seeds(item), rowOf(created.record));
        row.stop = stop === undefined ? noop : scope.add(stop);
        return row;
    };

    try {
        scope.add(effect(() => {
            const items = source();
            listOwner = ownerOf(items);
            const found = leaving.size === 0 ? rows : without(rows, leaving);
            leaving.clear();
            const keys = new Keys();
            const next = new Map<string, Row>();
            const old = new Set(rows.values());
            startBatch();
            try {
                items.forEach((value, i) => {
                    const k = keys.next(key(value));
                    let row = found.get(k);
                    if (row === undefined) row = make(k, value, i, items.length) ?? undefined;
                    else {
                        row.value(value);
                        row.position?.index(i);
                        row.position?.first(i === 0);
                        row.position?.last(i === items.length - 1);
                    }
                    if (row === undefined) return;
                    row.index = i;
                    row.key = key(value);
                    next.set(k, row);
                });
            } catch (error) {
                for (const row of next.values()) if (!old.has(row)) row.stop();
                throw error;
            } finally {
                endBatch();
            }

            const kept = new Set(next.values());
            for (const row of rows.values()) {
                if (kept.has(row)) continue;

                row.left = true;
                row.stop();
            }
            shown = items;
            const after = [...next.values()].flatMap((row) => row.nodes);
            arrange(boundary, nodes, after);
            server = null;
            nodes = after;
            rows = next;
        }));
    } catch (error) {
        try {
            scope.dispose();
        } catch (cleanupError) {
            throw new AggregateError([error, cleanupError], "List setup and cleanup failed");
        }
        throw error;
    }

    return () => scope.dispose();
}

function without(rows: Map<string, Row>, leaving: Set<Row>): Map<string, Row> {
    const keys = new Keys();
    const found = new Map<string, Row>();
    for (const row of rows.values()) {
        if (!leaving.has(row)) found.set(keys.next(row.key), row);
    }

    return found;
}

function rowOf(record: BoundaryRecord): BoundaryRecord {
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

