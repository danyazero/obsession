import {signal} from "alien-signals";
import type {Signal} from "./signals.ts";

export interface ListOwner<T> {
    (): readonly T[];

    (items: readonly T[]): void;
}

export interface ListState<T> extends ListOwner<T> {
    (items: readonly T[] | null | undefined): void;

    add(item: T): boolean;
}

interface Owner {
    value(): unknown;

    patch(changes: object): void;
}

const owners = new WeakMap<readonly unknown[], ListOwner<unknown>>();
const positions = new WeakMap<readonly unknown[], readonly number[]>();

export function listState<T>(first: readonly T[] | null | undefined): ListState<T> {
    const items = signal<readonly T[]>([]);
    const state = function (...args: [] | [readonly T[] | null | undefined]) {
        if (args.length === 0) return items();

        const next = Object.freeze([...(args[0] ?? [])]);
        owners.set(next, state as ListState<unknown>);
        items(next);
    } as ListState<T>;
    state.add = (item: T) => {
        state([...state(), item]);
        return true;
    };
    state(first);

    return state;
}

export function stateOwner(state: Signal<unknown>): Owner {
    return {
        value: () => state(),
        patch: (changes) => state({...(state() as object), ...changes}),
    };
}

export function ownerOf(items: readonly unknown[]): ListOwner<unknown> | undefined {
    return owners.get(items);
}

export function field(item: Owner, ...path: [string, ...string[]]): readonly unknown[] {
    const items = read(item.value(), path);
    if (items === undefined) return [];

    owners.set(items, function (...args: [] | [readonly unknown[]]) {
        if (args.length === 0) return read(item.value(), path) ?? [];

        const [name, ...rest] = path;
        item.patch({[name]: put((item.value() as Record<string, unknown>)[name], rest, args[0])});
    } as ListOwner<unknown>);

    return items;
}

function read(value: unknown, path: readonly string[]): readonly unknown[] | undefined {
    for (const name of path) value = (value as Record<string, unknown> | null | undefined)?.[name];

    return (value ?? undefined) as readonly unknown[] | undefined;
}

function put(value: unknown, path: readonly string[], items: readonly unknown[]): unknown {
    if (path.length === 0) return items;

    const [name, ...rest] = path;
    return {...(value as object), [name]: put((value as Record<string, unknown>)[name], rest, items)};
}

export function derive<T>(items: readonly T[], from: readonly unknown[], at: readonly number[]): readonly T[] {
    const owner = owners.get(from);
    if (owner === undefined) return items;

    const before = positions.get(from);
    owners.set(items, owner);
    positions.set(items, before === undefined ? at : at.map((i) => before[i]));

    return items;
}

export function positionIn(items: readonly unknown[], index: number): number {
    return positions.get(items)?.[index] ?? index;
}