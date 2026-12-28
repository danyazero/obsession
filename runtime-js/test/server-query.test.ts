// @vitest-environment happy-dom
import { effect, endBatch, signal, startBatch } from "alien-signals";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import { TRANSPORT } from "../src/call.ts";
import { descriptor } from "../src/descriptor.ts";
import { listen } from "../src/dom.ts";
import { nonNull } from "../src/errors.ts";
import { ownerOf } from "../src/list-state.ts";
import type { Page, PageError } from "../src/page.ts";
import { Queue, queued } from "../src/queue.ts";
import type { Inputs, QueryOptions, ServerQuery } from "../src/server-query.ts";
import { start } from "../src/start.ts";

const INVALID = ["app.Invalid", "java.lang.RuntimeException", "java.lang.Exception", "java.lang.Throwable"];
const FAILURE = `{"results":[],"error":{"at":0,"incident":"7c1e","message":"Too short","types":${JSON.stringify(INVALID)},"details":["text"]}}`;

let fetch: ReturnType<typeof vi.fn>;
let answers: ((response: Response) => void)[];
let errors: PageError[];
let stop: (() => void) | undefined;

beforeEach(() => {
    document.head.innerHTML = `<meta name="o:actions" content="/actions">`;
    answers = [];
    errors = [];
    fetch = vi.fn(() => new Promise<Response>(resolve => answers.push(resolve)));
    vi.stubGlobal("fetch", fetch);
    vi.spyOn(console, "error").mockImplementation(() => {});
});

afterEach(() => {
    stop?.();
    stop = undefined;
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    document.head.innerHTML = "";
});

function found(inputs: Inputs, saved?: string, options?: QueryOptions): ServerQuery {
    const state = saved === undefined ? "" : `<script type="application/json" id="o:state">{"0":{"q":{"found":${saved}}}}</script>`;
    document.body.innerHTML = `<!--$k3f9a id=0${saved === undefined ? "" : " ref=0"}--><!--/-->${state}`;
    let query!: ServerQuery;
    stop = start(descriptor(0, ""), u => {
        query = u.query("found", "k3f9a", "found$q7c2k", inputs, options);
    }, { onError: error => errors.push(error) });

    return query;
}

function sent(): unknown[] {
    return fetch.mock.calls.map(([, init]) => JSON.parse(init.body).runs[0].args);
}

async function settle() {
    await new Promise(resolve => setTimeout(resolve));
}

async function answer(request: number, body: string) {
    answers[request](new Response(body, { status: 200 }));
    await settle();
}

function fire(html: string, event: string, handler: () => void) {
    const element = document.createElement("div");
    element.innerHTML = html;
    listen(element.firstElementChild!, event, handler, false);
    element.firstElementChild!.dispatchEvent(new Event(event));
}

const value = (json: string) => `{"results":[{"value":${json}}]}`;

describe("first run", () => {
    test("without a value of the server, sends the request at once, and is pending in the first view", async () => {
        const query = found(() => ({ text: "mi" }));

        expect(fetch).toHaveBeenCalledOnce();
        expect(fetch.mock.calls[0][0]).toBe("/actions/k3f9a");
        expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual({ runs: [{ action: "found$q7c2k", args: { text: "mi" } }] });
        expect(query.status.pending()).toBe(true);
        expect(query.data()).toBeNull();

        await answer(0, value(`"Milk"`));

        expect(query.data()).toBe("Milk");
        expect(query.status.pending()).toBe(false);
        expect(fetch).toHaveBeenCalledOnce();
    });

    test.each([[`{"value":"Milk"}`, "Milk"], [`{"value":null}`, null]])("with the value %s of the server, sends nothing", async (saved, data) => {
        const query = found(() => ({ text: "mi" }), saved);
        await settle();

        expect(query.data()).toBe(data);
        expect(query.status.pending()).toBe(false);
        expect(fetch).not.toHaveBeenCalled();
    });

    test("with a failure of the server, has its status, sends nothing and does not report it again", async () => {
        const query = found(() => ({ text: "m" }), `{"error":{"incident":"7c1e","message":"Too short","types":${JSON.stringify(INVALID)},"details":["text"]}}`);
        await settle();

        expect(query.data()).toBeNull();
        expect(query.status.error()).toBe("Too short");
        expect(query.status.failedWith("app.Invalid")).toBe(true);
        expect(query.status.details("app.Invalid")).toEqual(["text"]);
        expect(fetch).not.toHaveBeenCalled();
        expect(errors).toEqual([]);
    });
});

describe("change of an input", () => {
    test("sends one request for all changes of one task", async () => {
        const text = signal("m");
        const page = signal(1);
        found(() => ({ text: text(), page: page() }), `{"value":null}`);

        text("mi");
        text("mil");
        page(2);
        expect(fetch).not.toHaveBeenCalled();
        await settle();

        expect(sent()).toEqual([{ text: "mil", page: 2 }]);
    });

    test("sends nothing when the inputs are again those of the current request", async () => {
        const text = signal("mi");
        const filter = signal<object>({ size: 1 });
        found(() => ({ text: text(), filter: filter() }), `{"value":null}`);

        text("mil");
        text("mi");
        filter({ size: 1 });
        await settle();

        expect(fetch).not.toHaveBeenCalled();
    });

    test("keeps the last value while the new request is in progress", async () => {
        const text = signal("mi");
        const query = found(() => ({ text: text() }), `{"value":"Milk"}`);

        text("br");
        expect(query.status.pending()).toBe(false);
        await settle();

        expect(query.data()).toBe("Milk");
        expect(query.status.pending()).toBe(true);
    });

    test("uses only the answer to the last request, also when an earlier answer comes later or never", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }));
        text("mi");
        await settle();
        text("mil");
        await settle();

        await answer(1, value(`"two"`));
        expect(query.data()).toBeNull();
        expect(query.status.pending()).toBe(true);

        await answer(2, value(`"three"`));
        expect(query.data()).toBe("three");
        expect(query.status.pending()).toBe(false);

        await answer(0, FAILURE);
        expect(query.data()).toBe("three");
        expect(query.status.failed()).toBe(false);
        expect(errors).toEqual([]);
    });

    test("after a failure of the server sends a request, which removes the error", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }), `{"error":{"message":"Too short","types":[]}}`);
        expect(query.status.failed()).toBe(true);

        text("mi");
        await settle();

        expect(sent()).toEqual([{ text: "mi" }]);
        expect(query.status.failed()).toBe(false);
    });

    test("runs again when the value of another query changes", async () => {
        const first = signal<string | null>(null);
        found(() => ({ first: first() }), `{"value":null}`);

        first("Milk");
        await settle();

        expect(sent()).toEqual([{ first: "Milk" }]);
    });
});

describe("failure", () => {
    test("is the status of the query and goes to onError", async () => {
        const query = found(() => ({ text: "m" }));

        await answer(0, FAILURE);

        expect(query.data()).toBeNull();
        expect(query.status.pending()).toBe(false);
        expect(query.status.error()).toBe("Too short");
        expect(query.status.details("app.Invalid")).toEqual(["text"]);
        expect(errors).toEqual([{ kind: "query", query: "found", error: expect.objectContaining({ message: "Too short" }) }]);
    });

    test("of the transport is a TransportException", async () => {
        fetch.mockRejectedValue(new TypeError("offline"));
        const query = found(() => ({}));
        await settle();

        expect(query.status.failedWith(TRANSPORT[0])).toBe(true);
    });

    test("of a later request keeps the last value", async () => {
        const text = signal("mi");
        const query = found(() => ({ text: text() }), `{"value":"Milk"}`);
        text("m");
        await settle();

        await answer(0, FAILURE);

        expect(query.data()).toBe("Milk");
        expect(query.status.failed()).toBe(true);
    });

    test("lets the same inputs send a new request, which removes the error", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }));
        await answer(0, FAILURE);

        text("mi");
        text("m");
        await settle();

        expect(sent()).toEqual([{ text: "m" }, { text: "m" }]);
        expect(query.status.failed()).toBe(false);
        expect(query.status.pending()).toBe(true);
    });

    test("of an input is a failure of the query, and no request is sent", async () => {
        const query = found(() => ({ size: nonNull<string>(null).length }));
        await settle();

        expect(fetch).not.toHaveBeenCalled();
        expect(query.status.failedWith("java.lang.NullPointerException")).toBe(true);
        expect(query.status.pending()).toBe(false);
        expect(errors).toHaveLength(1);
    });

    test("of an input that changes stops no other effect, and ignores the request in progress", async () => {
        const text = signal<string | null>("mi");
        const page = signal(1);
        const query = found(() => ({ page: page(), size: nonNull(text()).length }));
        const seen: unknown[] = [];
        const stop = effect(() => { seen.push(text()); });

        text(null);
        page(2);
        await settle();
        await answer(0, value(`"Milk"`));

        expect(seen).toEqual(["mi", null]);
        expect(query.data()).toBeNull();
        expect(query.status.failedWith("java.lang.NullPointerException")).toBe(true);
        expect(query.status.pending()).toBe(false);
        expect(errors).toHaveLength(1);

        text("mil");
        await settle();

        expect(sent()).toEqual([{ page: 1, size: 2 }, { page: 2, size: 3 }]);
        stop();
    });

    test("of an input without a request in progress lets the next request be pending", async () => {
        const text = signal<string | null>("mi");
        const query = found(() => ({ size: nonNull(text()).length }), `{"value":"Milk"}`);
        text(null);
        await settle();
        expect(query.status.failed()).toBe(true);

        text("mil");
        await settle();

        expect(query.status.failed()).toBe(false);
        expect(query.status.pending()).toBe(true);
    });

    test("of an effect that shows the value is reported, but it is not a failure of the query", async () => {
        const query = found(() => ({}));
        const stop = effect(() => {
            if (query.data() === "Milk") throw new TypeError("no view");
        });
        await answer(0, value(`"Milk"`));

        expect(query.status.failed()).toBe(false);
        expect(query.status.pending()).toBe(false);
        expect(errors).toEqual([{ kind: "query", query: "found", error: expect.any(TypeError) }]);
        stop();
    });
});

describe("refetch", () => {
    test("sends a request with the same inputs, and the earlier answer is ignored", async () => {
        const query = found(() => ({ text: "mi" }));

        query.refetch();
        await settle();
        await answer(0, value(`"old"`));
        expect(query.data()).toBeNull();
        await answer(1, value(`"new"`));

        expect(sent()).toEqual([{ text: "mi" }, { text: "mi" }]);
        expect(query.data()).toBe("new");
    });

    test("together with a change of an input sends one request", async () => {
        const text = signal("mi");
        const query = found(() => ({ text: text() }), `{"value":null}`);

        startBatch();
        text("mil");
        query.refetch();
        endBatch();
        query.refetch();
        await settle();
        await settle();

        expect(sent()).toEqual([{ text: "mil" }]);
    });

    test("does not make the next change with the same inputs send a request", async () => {
        const text = signal("mi");
        const query = found(() => ({ text: text() }), `{"value":null}`);
        query.refetch();
        await settle();

        text("mil");
        text("mi");
        await settle();

        expect(fetch).toHaveBeenCalledOnce();
    });
});

describe("list", () => {
    test("is owned by the query, and the next answer replaces its changes", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }), `{"value":["Milk","Bread"]}`, { list: true });

        ownerOf(query.data() as string[])!(["Bread"]);
        expect(query.data()).toEqual(["Bread"]);
        await settle();
        expect(fetch).not.toHaveBeenCalled();

        text("mi");
        await settle();
        await answer(0, value(`["Milk"]`));

        expect(query.data()).toEqual(["Milk"]);
        expect(ownerOf(query.data() as string[])).toBeDefined();
    });

    test("of java.util has no owner and can have a null", () => {
        const query = found(() => ({}), `{"value":["Milk",null]}`);

        expect(query.data()).toEqual(["Milk", null]);
        expect(ownerOf(query.data() as string[])).toBeUndefined();
    });
});

describe("debounce", () => {
    beforeEach(() => {
        vi.useFakeTimers();
    });

    afterEach(() => {
        vi.useRealTimers();
    });

    async function type(input: (text: string) => void, ...texts: string[]) {
        for (const text of texts) {
            input(text);
            await vi.advanceTimersByTimeAsync(200);
        }
    }

    test("sends the request when no input changed for the time, and is not pending before", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }), `{"value":null}`, { debounce: 300 });

        await type(text, "mi", "mil", "milk");
        await vi.advanceTimersByTimeAsync(99);
        expect(fetch).not.toHaveBeenCalled();
        expect(query.status.pending()).toBe(false);

        await vi.advanceTimersByTimeAsync(1);
        expect(sent()).toEqual([{ text: "milk" }]);
        expect(query.status.pending()).toBe(true);
    });

    test("does not delay the first request", () => {
        found(() => ({ text: "mi" }), undefined, { debounce: 300 });

        expect(sent()).toEqual([{ text: "mi" }]);
    });

    test("keeps the error of the last request during the wait", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }), `{"error":{"message":"Too short","types":[]}}`, { debounce: 300 });

        await type(text, "mi");
        expect(query.status.error()).toBe("Too short");

        await vi.advanceTimersByTimeAsync(100);
        expect(query.status.error()).toBeNull();
    });

    test("uses the answer that comes during the wait", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }), undefined, { debounce: 300 });

        await type(text, "mi");
        answers[0](new Response(value(`"one"`)));
        await vi.waitFor(() => expect(query.data()).toBe("one"), { interval: 1 });

        expect(fetch).toHaveBeenCalledOnce();
    });

    test("does not delay a refetch, which takes the inputs that wait", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }), `{"value":null}`, { debounce: 300 });

        await type(text, "mi");
        query.refetch();
        await vi.advanceTimersByTimeAsync(0);
        expect(sent()).toEqual([{ text: "mi" }]);

        await vi.advanceTimersByTimeAsync(1000);
        expect(fetch).toHaveBeenCalledOnce();
    });

    test("sends nothing after the unit stops", async () => {
        const text = signal("m");
        found(() => ({ text: text() }), `{"value":null}`, { debounce: 300 });

        await type(text, "mi");
        stop!();
        await vi.advanceTimersByTimeAsync(1000);

        expect(fetch).not.toHaveBeenCalled();
    });

    test("is cancelled when the query is disabled, and starts again when it is enabled", async () => {
        const text = signal("mi");
        found(() => ({ text: text() }), `{"value":null}`, { debounce: 300, enabled: () => text().length >= 2 });

        await type(text, "mil", "m");
        await vi.advanceTimersByTimeAsync(1000);
        expect(fetch).not.toHaveBeenCalled();

        await type(text, "br");
        expect(fetch).not.toHaveBeenCalled();
        await vi.advanceTimersByTimeAsync(100);
        expect(sent()).toEqual([{ text: "br" }]);
    });

    test("does not delay a change that a choice makes, which takes the text that waits", async () => {
        const text = signal("m");
        const open = signal(false);
        found(() => ({ text: text(), open: open() }), `{"value":null}`, { debounce: 300 });

        fire(`<input type="text">`, "input", () => text("mi"));
        await vi.advanceTimersByTimeAsync(200);
        expect(fetch).not.toHaveBeenCalled();

        fire(`<button></button>`, "click", () => open(true));
        await vi.advanceTimersByTimeAsync(0);
        expect(sent()).toEqual([{ text: "mi", open: true }]);

        await vi.advanceTimersByTimeAsync(1000);
        expect(fetch).toHaveBeenCalledOnce();
    });

    test("does not delay a choice in the task that also changed the text", async () => {
        const text = signal("m");
        const open = signal(false);
        found(() => ({ text: text(), open: open() }), `{"value":null}`, { debounce: 300 });

        fire(`<input type="text">`, "input", () => text("mi"));
        fire(`<button></button>`, "click", () => open(true));
        await vi.advanceTimersByTimeAsync(0);

        expect(sent()).toEqual([{ text: "mi", open: true }]);
    });

    test("delays the text after a choice again", async () => {
        const text = signal("m");
        found(() => ({ text: text() }), `{"value":null}`, { debounce: 300 });

        fire(`<button></button>`, "click", () => text(""));
        await vi.advanceTimersByTimeAsync(0);
        expect(sent()).toEqual([{ text: "" }]);

        fire(`<input type="text">`, "input", () => text("b"));
        await vi.advanceTimersByTimeAsync(299);
        expect(fetch).toHaveBeenCalledOnce();
        await vi.advanceTimersByTimeAsync(1);
        expect(sent()).toEqual([{ text: "" }, { text: "b" }]);
    });

    test("keeps the wait when a choice changes no input of the query", async () => {
        const text = signal("m");
        const other = signal(0);
        found(() => ({ text: text() }), `{"value":null}`, { debounce: 300 });

        fire(`<input type="text">`, "input", () => text("mi"));
        fire(`<button></button>`, "click", () => other(1));
        await vi.advanceTimersByTimeAsync(299);
        expect(fetch).not.toHaveBeenCalled();

        await vi.advanceTimersByTimeAsync(1);
        expect(sent()).toEqual([{ text: "mi" }]);
    });

    test("does not delay a change that a queued handler makes for a choice, but delays its change after an answer", async () => {
        const open = signal(0);
        found(() => ({ open: open() }), `{"value":null}`, { debounce: 300 });
        const handler = queued(new Queue(), { fail: vi.fn() } as unknown as Page)(null, async () => {
            open(1);
            await Promise.resolve();
            open(2);
        });

        fire(`<button></button>`, "click", handler);
        await vi.advanceTimersByTimeAsync(0);
        const first = sent();
        await vi.advanceTimersByTimeAsync(300);

        expect(first).toEqual([{ open: 1 }]);
        expect(sent()).toEqual([{ open: 1 }, { open: 2 }]);
    });

    test("does not delay the end of a request when the query is disabled", async () => {
        const open = signal(true);
        const query = found(() => ({}), undefined, { debounce: 300, enabled: () => open() });

        open(false);
        await vi.advanceTimersByTimeAsync(0);

        expect(query.status.pending()).toBe(false);
    });
});

describe("enabled", () => {
    test("that is false sends nothing and does not read the inputs", async () => {
        const user = signal<{ id: number } | null>(null);
        const query = found(() => ({ id: nonNull(user()).id }), undefined, { enabled: () => user() !== null });
        await settle();

        expect(fetch).not.toHaveBeenCalled();
        expect(query.data()).toBeNull();
        expect(query.status.pending()).toBe(false);
        expect(errors).toEqual([]);

        user({ id: 7 });
        await settle();

        expect(sent()).toEqual([{ id: 7 }]);
    });

    test("that becomes false ignores the request in progress, and that becomes true sends it again", async () => {
        const open = signal(true);
        const query = found(() => ({ text: "mi" }), undefined, { enabled: () => open() });

        open(false);
        await settle();
        expect(query.status.pending()).toBe(false);
        await answer(0, value(`"Milk"`));
        expect(query.data()).toBeNull();

        open(true);
        await settle();

        expect(sent()).toEqual([{ text: "mi" }, { text: "mi" }]);
        expect(query.status.pending()).toBe(true);
    });

    test("that becomes false keeps the value, and that becomes true sends nothing for the same inputs", async () => {
        const open = signal(true);
        const text = signal("mi");
        const query = found(() => ({ text: text() }), `{"value":"Milk"}`, { enabled: () => open() });

        open(false);
        await settle();
        expect(query.data()).toBe("Milk");
        open(true);
        await settle();
        expect(fetch).not.toHaveBeenCalled();

        open(false);
        await settle();
        text("br");
        await settle();
        expect(fetch).not.toHaveBeenCalled();
        open(true);
        await settle();
        expect(sent()).toEqual([{ text: "br" }]);
    });

    test("that is false makes refetch do nothing, also later", async () => {
        const open = signal(true);
        const query = found(() => ({}), `{"value":"Milk"}`, { enabled: () => open() });
        open(false);
        await settle();

        query.refetch();
        await settle();
        open(true);
        await settle();

        expect(fetch).not.toHaveBeenCalled();
    });

    test("that throws is a failure of the query", async () => {
        const query = found(() => ({}), undefined, { enabled: () => nonNull<string>(null).length > 2 });
        await settle();

        expect(fetch).not.toHaveBeenCalled();
        expect(query.status.failedWith("java.lang.NullPointerException")).toBe(true);
    });
});

describe("removed unit", () => {
    test("ignores the answer of a request in progress", async () => {
        const query = found(() => ({}));

        stop!();
        await answer(0, value(`"Milk"`));

        expect(query.data()).toBeNull();
        expect(errors).toEqual([]);
    });

    test("sends no request that waits, and no new request", async () => {
        const text = signal("m");
        const query = found(() => ({ text: text() }), `{"value":null}`);
        text("mi");
        query.refetch();

        stop!();
        await settle();
        text("mil");
        await settle();

        expect(fetch).not.toHaveBeenCalled();
    });
});
