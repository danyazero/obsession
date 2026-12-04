import { endBatch, signal, startBatch } from "alien-signals";
import reconcileArrays from "dom-expressions/src/reconcile.js";
import type { BoundaryRecord } from "../index.ts";
import { owner } from "../index.ts";
import type { Descriptor, State } from "../descriptor.ts";
import type { Item, UnitFunction } from "../bind.ts";
import type { Dispose } from "../scope.ts";
import type { Signal } from "../signals.ts";
import type { Props } from "../state.ts";
import type { Page } from "../page.ts";
import { Keys } from "../escape.ts";
import { effect, own } from "../scope.ts";
import { ownerOf, type ListState } from "../list-state.ts";

type BindUnit = (page: Page, record: BoundaryRecord, descriptor: Descriptor, fn: UnitFunction,
    given: Props | null, seeds: (() => State) | undefined, row?: BoundaryRecord) => void;

interface Row {
    readonly value: Signal<unknown>;
    readonly position: { index: Signal<number>; first: Signal<boolean>; last: Signal<boolean> } | null;
    readonly nodes: Node[];
    readonly stop: Dispose;
}

export function bindList(
    page: Page,
    boundary: BoundaryRecord,
    descriptor: Descriptor,
    fn: UnitFunction,
    source: () => readonly unknown[] | null | undefined,
    key: (item: any) => unknown,
    seeds: ((item: Item) => State) | undefined,
    position: boolean,
    bind: BindUnit,
): void {
    const boundaries = page.boundaries;
    let server: Map<string, BoundaryRecord> | null = new Map(boundary.items.map((item) => [item.key!, item]));
    let nodes = boundary.items.flatMap((item) => boundaries.nodes(item));
    let rows = new Map<string, Row>();
    let listOwner: ListState<unknown> | undefined;

    const edit = (current: unknown, change: (items: unknown[], at: number) => void) => {
        if (listOwner === undefined) throw new Error("The row cannot change its list, because the list is not a list state");
        const items = [...listOwner()];
        const at = items.indexOf(current);
        if (at < 0) throw new Error("The row cannot change its list, because its item is not in the list");
        change(items, at);
        listOwner(items);
    };

    const make = (k: string, first: unknown, i: number, size: number): Row | null => {
        const found = server?.get(k);
        const created = found === undefined
            ? boundaries.clone(boundary, descriptor)
            : { record: found, nodes: boundaries.nodes(found) };
        if (created === null) return null;

        const value = signal(first);
        const place = position
            ? { index: signal(i), first: signal(i === 0), last: signal(i === size - 1) }
            : null;
        const item: Item = Object.freeze({
            value: () => value(),
            pending: () => false,
            error: () => null,
            patch: (changes: object) => edit(value(), (items, at) => {
                items[at] = { ...(items[at] as object), ...changes };
            }),
            replace: (next: unknown) => edit(value(), (items, at) => {
                items[at] = next;
            }),
            remove: () => edit(value(), (items, at) => {
                items.splice(at, 1);
            }),
            ...(place === null ? {} : {
                index: () => place.index(),
                first: () => place.first(),
                last: () => place.last(),
            }),
        });
        const stop = own(() => bind(page, created.record, descriptor, fn, item as unknown as Props,
            seeds === undefined ? undefined : () => seeds(item), rowOf(created.record)));
        return { value, position: place, nodes: created.nodes, stop };
    };

    effect(() => {
        const items = source() ?? [];
        listOwner = ownerOf(items);
        const keys = new Keys();
        const next = new Map<string, Row>();
        startBatch();
        try {
            items.forEach((value, i) => {
                const k = keys.next(key(value));
                let row = rows.get(k);
                if (row === undefined) row = make(k, value, i, items.length) ?? undefined;
                else {
                    row.value(value);
                    row.position?.index(i);
                    row.position?.first(i === 0);
                    row.position?.last(i === items.length - 1);
                }
                if (row !== undefined) next.set(k, row);
            });
        } catch (error) {
            for (const [k, row] of next) if (!rows.has(k)) row.stop();
            throw error;
        } finally {
            endBatch();
        }

        for (const [k, row] of rows) if (!next.has(k)) row.stop();
        const after = [...next.values()].flatMap((row) => row.nodes);
        arrange(boundary, nodes, after);
        server = null;
        nodes = after;
        rows = next;
    });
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

