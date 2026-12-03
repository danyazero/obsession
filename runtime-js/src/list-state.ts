import {signal} from "alien-signals";

export interface ListState<T> {
    (): readonly T[];

    (items: readonly T[] | null | undefined): void;

    add(item: T): boolean;
}

const owners = new WeakMap<readonly unknown[], ListState<unknown>>();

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

export function ownerOf(items: readonly unknown[]): ListState<unknown> | undefined {
    return owners.get(items);
}

export function derive<T>(items: readonly T[], from: readonly unknown[]): readonly T[] {
    const owner = owners.get(from);
    if (owner !== undefined) owners.set(items, owner);

    return items;
}