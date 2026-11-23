import { computed } from "alien-signals";
import { effect as react, own } from "./owner.ts";

export const sharedConfig = {};

export function root<T>(fn: (dispose: () => void) => T): T {
    let result!: T;
    let stop: (() => void) | undefined;
    let disposed = false;
    const dispose = () => {
        disposed = true;
        stop?.();
    };
    stop = own(() => {
        result = fn(dispose);
    });
    if (disposed) stop();

    return result;
}

export function effect<T>(fn: (previous: T) => T, initial: T): void {
    let previous = initial;
    react(() => {
        previous = fn(previous);
    });
}

export function memo<T>(fn: (previous?: T) => T): () => T {
    return computed(fn);
}

export function untrack<T>(fn: () => T): T {
    return fn();
}

export function getOwner(): null {
    return null;
}

export function createComponent<P, R>(component: (props: P) => R, props: P): R {
    return untrack(() => component(props));
}

export function mergeProps(...sources: (object | null | undefined)[]): object {
    const target = {};
    for (const source of sources) {
        if (source) Object.defineProperties(target, Object.getOwnPropertyDescriptors(source));
    }

    return target;
}
