export interface Signal<T> {
    (): T;
    (value: T): void;
}

export function setValue<T>(signal: Signal<T>, value: T): T {
    signal(value);
    return value;
}

export function preStep(signal: Signal<number>, delta: number): number {
    const next = signal() + delta;
    signal(next);
    return next;
}

export function postStep(signal: Signal<number>, delta: number): number {
    const previous = signal();
    signal(previous + delta);
    return previous;
}

export function preIntStep(signal: Signal<number>, delta: number): number {
    const next = (signal() + delta) | 0;
    signal(next);
    return next;
}

export function postIntStep(signal: Signal<number>, delta: number): number {
    const previous = signal();
    signal((previous + delta) | 0);
    return previous;
}
