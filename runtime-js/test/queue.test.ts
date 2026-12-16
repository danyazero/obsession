import { describe, expect, test } from "vitest";
import { Queue } from "../src/queue.ts";

function gate() {
    let open!: () => void;
    const promise = new Promise<void>(resolve => open = resolve);
    return { promise, open };
}

async function settle() {
    for (let i = 0; i < 10; i++) await Promise.resolve();
}

describe("Queue", () => {
    test("starts a handler only after the handler before it ends", async () => {
        const queue = new Queue();
        const first = gate();
        const steps: string[] = [];

        const one = queue.run(async () => {
            steps.push("one starts");
            await first.promise;
            steps.push("one ends");
        });
        const two = queue.run(async () => {
            steps.push("two starts");
        });
        await settle();

        expect(steps).toEqual(["one starts"]);

        first.open();
        await Promise.all([one, two]);

        expect(steps).toEqual(["one starts", "one ends", "two starts"]);
    });

    test("starts the next handler after a handler that failed, and gives the failure to its caller", async () => {
        const queue = new Queue();
        const failure = new Error("no");

        const one = queue.run(async () => { throw failure; });
        const two = queue.run(async () => "done");

        await expect(one).rejects.toBe(failure);
        await expect(two).resolves.toBe("done");
    });

    test("after stop, discards a handler that did not start, and lets the started handler end", async () => {
        const queue = new Queue();
        const first = gate();
        const steps: string[] = [];

        const one = queue.run(async () => {
            steps.push("one starts");
            await first.promise;
            steps.push("one ends");
        });
        const two = queue.run(async () => {
            steps.push("two starts");
        });
        await settle();
        queue.stop();
        first.open();
        await Promise.all([one, two]);

        expect(steps).toEqual(["one starts", "one ends"]);
    });

    test("after stop, starts no new handler", async () => {
        const queue = new Queue();
        queue.stop();
        let started = false;

        await queue.run(async () => { started = true; });

        expect(started).toBe(false);
    });
});
