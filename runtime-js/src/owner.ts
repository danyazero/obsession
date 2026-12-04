import { effect as react, effectScope, setActiveSub } from "alien-signals";

export type Dispose = () => void;

let current: Set<Dispose> | null = null;

export function onStop(cleanup: Dispose) {
    current?.add(cleanup);
}

export function own(fn: () => void): Dispose {
    const parent = current;
    const children = new Set<Dispose>();
    const previous = setActiveSub(undefined);
    let failed = false;
    let error: unknown;
    let stop: Dispose;

    current = children;
    try {
        stop = effectScope(() => {
            try {
                fn();
            } catch (e) {
                failed = true;
                error = e;
            }
        });
    } finally {
        current = parent;
        setActiveSub(previous);
    }

    let disposed = false;
    const dispose = () => {
        if (disposed) return;

        disposed = true;
        parent?.delete(dispose);
        stop();
        for (const child of [...children].reverse()) {
            child();
        }
    };
    parent?.add(dispose);

    if (failed) {
        dispose();
        throw error;
    }

    return dispose;
}

export function effect(fn: () => void): Dispose {
    const owner = current;

    return react(() => {
        const previous = current;
        current = owner;
        try {
            fn();
        } finally {
            current = previous;
        }
    });
}
