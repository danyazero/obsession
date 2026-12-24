import { effect } from "alien-signals";
import { describe, expect, test, vi } from "vitest";
import { JavaException } from "../src/errors.ts";
import type { Page } from "../src/page.ts";
import { Queue, queued } from "../src/queue.ts";
import { HandlerStatus } from "../src/status.ts";

const INVALID = ["app.ValidationException", "java.lang.RuntimeException", "java.lang.Exception", "java.lang.Throwable"];

function gate() {
    let open!: () => void;
    const promise = new Promise<void>(resolve => open = resolve);
    return { promise, open };
}

async function settle() {
    for (let i = 0; i < 10; i++) await Promise.resolve();
}

function page() {
    const fail = vi.fn<Page["fail"]>();
    return { page: { fail } as unknown as Page, fail };
}

describe("HandlerStatus", () => {
    test("is idle at the start", () => {
        const status = new HandlerStatus("save");

        expect(status.pending()).toBe(false);
        expect(status.error()).toBeNull();
        expect(status.failed()).toBe(false);
        expect(status.failedWith("java.lang.Exception")).toBe(false);
        expect(status.details("app.ValidationException")).toBeNull();
    });

    test("gives the message, the types and the details of the failure", () => {
        const status = new HandlerStatus("save");

        status.fail(new JavaException("Too long", INVALID, ["title"]));

        expect(status.error()).toBe("Too long");
        expect(status.failed()).toBe(true);
        expect(status.failedWith("java.lang.Exception")).toBe(true);
        expect(status.failedWith("java.io.IOException")).toBe(false);
        expect(status.details("app.ValidationException")).toEqual(["title"]);
        expect(status.details("java.io.IOException")).toBeNull();
    });

    test("gives no details for a failure without details", () => {
        const status = new HandlerStatus("save");

        status.fail(new JavaException("No", INVALID));

        expect(status.details("app.ValidationException")).toBeNull();
    });

    test("gives no message for a failure without a message, but is failed", () => {
        const status = new HandlerStatus("save");

        status.fail(new JavaException(null, INVALID));

        expect(status.error()).toBeNull();
        expect(status.failed()).toBe(true);
        expect(status.failedWith("app.ValidationException")).toBe(true);
    });

    test("removes the error on clear, and keeps the pending call", () => {
        const status = new HandlerStatus("save");
        status.enter();
        status.fail(new JavaException("No", INVALID));

        status.clear();

        expect(status.failed()).toBe(false);
        expect(status.pending()).toBe(true);
    });

    test("changes the error and the pending call together when a call is made", () => {
        const status = new HandlerStatus("save");
        status.fail(new JavaException("No", INVALID));
        const seen: string[] = [];
        const stop = effect(() => {
            seen.push(`pending=${status.pending()} failed=${status.failed()}`);
        });

        status.enter();
        stop();

        expect(seen).toEqual(["pending=false failed=true", "pending=true failed=false"]);
    });
});

describe("queued", () => {
    test("is pending from the call until the end of the handler, also while the call waits in the queue", async () => {
        const queue = new Queue();
        const { page: p } = page();
        const handlers = queued(queue, p);
        const status = handlers.status("save");
        const first = gate();
        const second = gate();
        handlers(null, () => first.promise)();

        const saved = handlers(status, () => second.promise)();
        expect(status.pending()).toBe(true);

        first.open();
        await settle();
        expect(status.pending()).toBe(true);

        second.open();
        await saved;
        expect(status.pending()).toBe(false);
    });

    test("gives the same status for the same name", () => {
        const handlers = queued(new Queue(), page().page);

        expect(handlers.status("save")).toBe(handlers.status("save"));
        expect(handlers.status("save")).not.toBe(handlers.status("remove"));
    });

    test("removes the error when a call enters the queue, before it starts", async () => {
        const queue = new Queue();
        const handlers = queued(queue, page().page);
        const status = handlers.status("save");
        status.fail(new JavaException("No", INVALID));
        const first = gate();
        handlers(null, () => first.promise)();

        const saved = handlers(status, async () => {})();

        expect(status.failed()).toBe(false);
        first.open();
        await saved;
    });

    test("shows the failure of a call while its handler still runs, and removes it when the next call starts", async () => {
        const handlers = queued(new Queue(), page().page);
        const status = handlers.status("save");
        const failed = gate();
        const rest = gate();

        const one = handlers(status, async () => {
            status.fail(new JavaException("No", INVALID));
            failed.open();
            await rest.promise;
        })();
        const two = handlers(status, async () => {})();
        await failed.promise;

        expect(status.error()).toBe("No");
        expect(status.pending()).toBe(true);

        rest.open();
        await one;
        await two;
        expect(status.error()).toBeNull();
        expect(status.pending()).toBe(false);
    });

    test("shows the outcome of the last call", async () => {
        const handlers = queued(new Queue(), page().page);
        const status = handlers.status("save");
        const first = gate();

        const one = handlers(status, async () => {
            await first.promise;
            status.fail(new JavaException("No", INVALID));
        })();
        const two = handlers(status, async () => {})();
        first.open();
        await one;
        await two;

        expect(status.failed()).toBe(false);
        expect(status.pending()).toBe(false);
    });

    test("reports a failure that the handler does not catch to the page, with the name of the handler", async () => {
        const { page: p, fail } = page();
        const handlers = queued(new Queue(), p);
        const status = handlers.status("save");
        const error = new TypeError("x is undefined");

        await handlers(status, async () => { throw error; })();

        expect(fail).toHaveBeenCalledExactlyOnceWith("save", error);
        expect(status.failed()).toBe(false);
        expect(status.pending()).toBe(false);
    });

    test("keeps a Java exception that the browser throws and the handler does not catch in the status, as a failure of the server", async () => {
        const { page: p, fail } = page();
        const handlers = queued(new Queue(), p);
        const status = handlers.status("save");
        const error = new JavaException("/ by zero", ["java.lang.ArithmeticException", "java.lang.RuntimeException"]);

        await handlers(status, async () => { throw error; })();

        expect(fail).toHaveBeenCalledExactlyOnceWith("save", error);
        expect(status.failed()).toBe(true);
        expect(status.error()).toBe("/ by zero");
        expect(status.failedWith("java.lang.ArithmeticException")).toBe(true);
    });

    test("reports a failure of a handler without a status with no name", async () => {
        const { page: p, fail } = page();
        const error = new JavaException("No", INVALID);

        await queued(new Queue(), p)(null, async () => { throw error; })();

        expect(fail).toHaveBeenCalledExactlyOnceWith(null, error);
    });

    test("is not pending after the queue drops the call", async () => {
        const queue = new Queue();
        const { page: p, fail } = page();
        const handlers = queued(queue, p);
        const status = handlers.status("save");
        const handler = vi.fn(async () => {});
        queue.stop();

        await handlers(status, handler)();

        expect(handler).not.toHaveBeenCalled();
        expect(status.pending()).toBe(false);
        expect(fail).not.toHaveBeenCalled();
    });
});
