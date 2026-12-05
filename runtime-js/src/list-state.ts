import {signal} from "alien-signals";

export interface ListState<T> {
    (): readonly T[];

    (items: readonly T[] | null | undefined): void;

    add(item: T): boolean;
}

const owners = new WeakMap<readonly unknown[], ListState<unknown>>();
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

export function ownerOf(items: readonly unknown[]): ListState<unknown> | undefined {
    return owners.get(items);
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