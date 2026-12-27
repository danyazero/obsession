// @vitest-environment happy-dom
import { effect } from "alien-signals";
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import { TRANSPORT } from "../src/call.ts";
import { descriptor } from "../src/descriptor.ts";
import { nonNull } from "../src/errors.ts";
import type { PageError } from "../src/page.ts";
import type { Inputs, ServerQuery } from "../src/server-query.ts";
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

function found(inputs: Inputs, saved?: string): ServerQuery {
    const state = saved === undefined ? "" : `<script type="application/json" id="o:state">{"0":{"q":{"found":${saved}}}}</script>`;
    document.body.innerHTML = `<!--$k3f9a id=0${saved === undefined ? "" : " ref=0"}--><!--/-->${state}`;
    let query!: ServerQuery;
    stop = start(descriptor(0, ""), u => {
        query = u.query("found", "k3f9a", "found$q7c2k", inputs);
    }, { onError: error => errors.push(error) });

    return query;
}

async function settle() {
    await new Promise(resolve => setTimeout(resolve));
}

async function answer(request: number, body: string) {
    answers[request](new Response(body, { status: 200 }));
    await settle();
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

    test("of an input is a failure of the query, and no request is sent", async () => {
        const query = found(() => ({ size: nonNull<string>(null).length }));
        await settle();

        expect(fetch).not.toHaveBeenCalled();
        expect(query.status.failedWith("java.lang.NullPointerException")).toBe(true);
        expect(query.status.pending()).toBe(false);
        expect(errors).toHaveLength(1);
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

describe("removed unit", () => {
    test("ignores the answer of a request in progress", async () => {
        const query = found(() => ({}));

        stop!();
        await answer(0, value(`"Milk"`));

        expect(query.data()).toBeNull();
        expect(errors).toEqual([]);
    });
});
