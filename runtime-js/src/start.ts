import { kind } from "./descriptor.ts";
import type { Descriptor } from "./descriptor.ts";
import { index } from "./index.ts";
import type { Dispose } from "./scope.ts";
import { Page, type HydrationError } from "./page.ts";
import { Binder, type UnitFunction } from "./bind.ts";
import { showFailure } from "./failure.ts";

export interface StartOptions {
    readonly root?: Node;
    readonly onError?: (error: HydrationError) => void;
}

const running = new WeakSet<Node>();

export function start(descriptor: Descriptor, fn: UnitFunction, options: StartOptions = {}): Dispose {
    const root = options.root ?? document.body;
    const owner = root.ownerDocument ?? (root as Document);
    const page = new Page(owner, options.onError);
    if (running.has(root)) {
        page.report("The page is not started again", [
            "The runtime already runs on this root. Call the dispose of the first start before a new start",
        ]);
        return () => {};
    }

    const failure = owner.getElementById("o:failure");
    if (failure !== null) {
        showFailure(root as ParentNode, failure, page);
        return () => {};
    }

    const { top, problems } = index(root);
    if (problems.length > 0) page.report("The markup of the page has problems", problems);

    const record = top.children.get(0);
    if (record === undefined) {
        page.report("The page stays static", ["There is no root boundary with the id 0"]);
        return () => {};
    }

    const problem = kind(record, "c");
    if (problem !== null) {
        page.report("The page stays static", [problem]);
        return () => {};
    }

    running.add(root);
    let stop: Dispose;
    const binder = new Binder(page);
    try {
        stop = binder.bind(record, descriptor, fn, null, undefined) ?? (() => {});
    } catch (error) {
        running.delete(root);
        page.report("The page stays static, because its binding failed", [String(error)]);
        return () => {};
    }

    let disposed = false;
    return () => {
        if (disposed) return;
        disposed = true;
        running.delete(root);
        stop();
    };
}
