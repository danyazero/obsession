// @vitest-environment happy-dom
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import { call, run, TRANSPORT } from "../src/call.ts";
import { caught, JavaException } from "../src/errors.ts";
import { HandlerStatus } from "../src/status.ts";

const INVALID = ["app.ValidationException", "java.lang.RuntimeException", "java.lang.Exception", "java.lang.Throwable"];

let fetch: ReturnType<typeof vi.fn>;

beforeEach(() => {
    document.head.innerHTML = `<meta name="o:actions" content="/app/_obsession/actions">`;
    fetch = vi.fn();
    vi.stubGlobal("fetch", fetch);
});

afterEach(() => {
    vi.unstubAllGlobals();
    document.head.innerHTML = "";
});

function json(status: number, body: string) {
    return new Response(body, { status, headers: { "Content-Type": "application/json" } });
}

function answer(status: number, body: string) {
    fetch.mockResolvedValue(json(status, body));
}

function sent(call: number) {
    return JSON.parse(fetch.mock.calls[call][1].body).runs;
}

function runs(title: string) {
    return [
        { action: "add", args: () => ({ title }) },
        { action: "add.2", args: () => ({}) },
    ];
}

describe("call", () => {
    test("sends the runs to the address of the document", async () => {
        answer(200, `{"results":[{"set":{"saved":7}},{}]}`);

        const result = await call(null, "k3f9a", runs("Milk"));

        expect(fetch).toHaveBeenCalledOnce();
        const [url, init] = fetch.mock.calls[0];
        expect(url).toBe("/app/_obsession/actions/k3f9a");
        expect(init.method).toBe("POST");
        expect(init.headers).toEqual({ "Content-Type": "application/json" });
        expect(JSON.parse(init.body)).toEqual({ runs: [{ action: "add", args: { title: "Milk" } }, { action: "add.2", args: {} }] });
        expect(result.hash).toBe("k3f9a");
        expect(result.outcome).toEqual({ kind: "done", results: [{ set: { saved: 7 } }, {}] });
    });

    test("sends and reads the numbers that JSON does not have", async () => {
        answer(200, `{"results":[{"value":{"$double":"NaN"}},{"set":{"limits":[{"$double":"-Infinity"}],"title":"NaN"}}]}`);

        const result = await call(null, "k3f9a", [
            { action: "add", args: () => ({ rate: NaN, task: { limit: Infinity } }) },
            { action: "add.2", args: () => ({}) },
        ]);

        expect(sent(0)[0].args).toEqual({ rate: "NaN", task: { limit: "Infinity" } });
        expect(result.outcome).toEqual({ kind: "done", results: [{ value: NaN }, { set: { limits: [-Infinity], title: "NaN" } }] });
    });

    test("calculates the arguments when it sends the request", async () => {
        answer(200, `{"results":[{}]}`);
        let title = "Milk";
        const pending = call(null, "k3f9a", [{ action: "add", args: () => ({ title }) }]);
        title = "Bread";
        await pending;

        expect(sent(0)[0].args).toEqual({ title: "Milk" });
    });

    test("does not send an argument that an earlier run of the request writes", async () => {
        answer(200, `{"results":[{"set":{"saved":7}},{},{}]}`);

        await call(null, "k3f9a", [
            { action: "add", args: () => ({ title: "Milk" }), writes: ["saved"] },
            { action: "add.2", args: () => ({ title: "Milk" }) },
            { action: "add.3", args: () => ({ saved: 3, title: "Milk" }) },
        ]);

        expect(sent(0)).toEqual([
            { action: "add", args: { title: "Milk" } },
            { action: "add.2", args: { title: "Milk" } },
            { action: "add.3", args: { title: "Milk" } },
        ]);
    });

    test("gives the exception of the run that failed", async () => {
        answer(200, `{"results":[],"error":{"at":0,"incident":"7f3c","message":"Too long","types":${JSON.stringify(INVALID)},"details":{"field":"title"}}}`);

        const { outcome } = await call(null, "k3f9a", runs("Milk"));

        expect(outcome.kind).toBe("failed");
        if (outcome.kind !== "failed") return;
        expect(outcome.results).toEqual([]);
        expect(outcome.exception).toBeInstanceOf(JavaException);
        expect(outcome.exception.message).toBe("Too long");
        expect(outcome.exception.types).toEqual(INVALID);
        expect(outcome.exception.details).toEqual({ field: "title" });
    });

    test("gives a null message if the exception has none", async () => {
        answer(200, `{"results":[{}],"error":{"at":1,"message":null,"types":["java.lang.IllegalStateException"]}}`);

        const { outcome } = await call(null, "k3f9a", runs("Milk"));

        expect(outcome.kind === "failed" && outcome.exception.message).toBeNull();
    });
});

describe("a failure of the transport", () => {
    async function lost(): Promise<JavaException> {
        const { outcome } = await call(null, "k3f9a", runs("Milk"));
        expect(outcome.kind).toBe("lost");
        if (outcome.kind !== "lost") throw new Error("not lost");
        return outcome.exception;
    }

    test("has the type list of TransportException", async () => {
        fetch.mockRejectedValue(new TypeError("Failed to fetch"));

        const exception = await lost();

        expect(exception.message).toBe("No connection to the server");
        expect(exception.types).toEqual(TRANSPORT);
        expect(caught(exception, ["ua.danyazero.obsession.api.action.TransportException"])).toBe(true);
        expect(caught(exception, ["java.lang.Exception"])).toBe(true);
    });

    test("is a status other than 200", async () => {
        answer(503, `{"results":[]}`);

        expect((await lost()).message).toBe("The server answered with the status 503");
    });

    test("is a body that is not JSON", async () => {
        answer(200, `<html>Login</html>`);

        expect((await lost()).message).toBe("The server sent no JSON");
    });

    test.each([
        ["null", `null`],
        ["no results", `{}`],
        ["too few results", `{"results":[{}]}`],
        ["a result that is not an object", `{"results":[1,{}]}`],
        ["an error at a wrong position", `{"results":[],"error":{"at":1,"message":"No","types":[]}}`],
        ["an error after the last run", `{"results":[{},{}],"error":{"at":2,"message":"No","types":[]}}`],
        ["an error without types", `{"results":[],"error":{"at":0,"message":"No"}}`],
        ["a message that is not text", `{"results":[],"error":{"at":0,"message":5,"types":[]}}`],
    ])("is a response with %s", async (_, body) => {
        answer(200, body);

        expect((await lost()).message).toBe("The server sent a response that has a wrong form");
    });

    test("is a document without the address of the actions", async () => {
        document.head.innerHTML = "";

        expect((await lost()).message).toBe("The page has no address of the actions");
        expect(fetch).not.toHaveBeenCalled();
    });
});

const FAILED = `{"results":[{"set":{"saved":7}}],"error":{"at":1,"message":"Too long","types":${JSON.stringify(INVALID)}}}`;

describe("run", () => {
    function three(values: { saved: number, title: string }) {
        return [
            { action: "add", args: () => ({ title: values.title }), writes: ["saved"] },
            { action: "add.2", args: () => ({}) },
            { action: "add.3", args: () => ({ saved: values.saved, title: values.title }) },
        ];
    }

    test("gives the result of each run that the server did", async () => {
        answer(200, `{"results":[{"set":{"saved":7}},{"value":2},{}]}`);
        const request = await call(null, "k3f9a", three({ saved: 0, title: "Milk" }));

        expect(await run(request, 0)).toEqual({ set: { saved: 7 } });
        expect(await run(request, 1)).toEqual({ value: 2 });
        expect(await run(request, 2)).toEqual({});
        expect(fetch).toHaveBeenCalledOnce();
    });

    test("throws the exception at the run that failed", async () => {
        answer(200, FAILED);
        const request = await call(null, "k3f9a", three({ saved: 0, title: "Milk" }));

        expect(await run(request, 0)).toEqual({ set: { saved: 7 } });
        await expect(run(request, 1)).rejects.toMatchObject({ message: "Too long", types: INVALID });
    });

    test("sends a run after the failed run in a new request with the arguments of this moment", async () => {
        fetch.mockResolvedValueOnce(json(200, FAILED)).mockResolvedValueOnce(json(200, `{"results":[{"value":5}]}`));
        const values = { saved: 0, title: "Milk" };
        const request = await call(null, "k3f9a", three(values));
        values.saved = 7;
        values.title = "Bread";

        expect(await run(request, 2)).toEqual({ value: 5 });
        expect(fetch).toHaveBeenCalledTimes(2);
        expect(fetch.mock.calls[1][0]).toBe("/app/_obsession/actions/k3f9a");
        expect(sent(1)).toEqual([{ action: "add.3", args: { saved: 7, title: "Bread" } }]);
    });

    test("joins the later runs to the new request", async () => {
        fetch.mockResolvedValueOnce(json(200, `{"results":[],"error":{"at":0,"message":"No","types":${JSON.stringify(INVALID)}}}`))
            .mockResolvedValueOnce(json(200, `{"results":[{"set":{"saved":8}},{"value":1}]}`));
        const request = await call(null, "k3f9a", three({ saved: 0, title: "Milk" }));

        await expect(run(request, 0)).rejects.toThrow("No");
        expect(await run(request, 1)).toEqual({ set: { saved: 8 } });
        expect(await run(request, 2)).toEqual({ value: 1 });
        expect(fetch).toHaveBeenCalledTimes(2);
        expect(sent(1).map((each: { action: string }) => each.action)).toEqual(["add.2", "add.3"]);
    });

    test("sends a new request again if a run of the new request fails", async () => {
        fetch.mockResolvedValueOnce(json(200, `{"results":[],"error":{"at":0,"message":"No","types":${JSON.stringify(INVALID)}}}`))
            .mockResolvedValueOnce(json(200, `{"results":[],"error":{"at":0,"message":"Again","types":${JSON.stringify(INVALID)}}}`))
            .mockResolvedValueOnce(json(200, `{"results":[{}]}`));
        const request = await call(null, "k3f9a", three({ saved: 3, title: "Milk" }));

        await expect(run(request, 0)).rejects.toThrow("No");
        await expect(run(request, 1)).rejects.toThrow("Again");
        expect(await run(request, 2)).toEqual({});
        expect(sent(2)).toEqual([{ action: "add.3", args: { saved: 3, title: "Milk" } }]);
    });

    test("throws the same exception of the transport at each run and sends nothing again", async () => {
        fetch.mockRejectedValue(new TypeError("Failed to fetch"));
        const request = await call(null, "k3f9a", three({ saved: 0, title: "Milk" }));

        const first = await run(request, 0).catch(error => error);
        const third = await run(request, 2).catch(error => error);

        expect(first).toBeInstanceOf(JavaException);
        expect(first.types).toEqual(TRANSPORT);
        expect(third).toBe(first);
        expect(fetch).toHaveBeenCalledOnce();
    });

    test("rejects a position that the request does not have", async () => {
        answer(200, `{"results":[{}]}`);
        const request = await call(null, "k3f9a", [{ action: "add", args: () => ({}) }]);

        await expect(run(request, 1)).rejects.toThrow(RangeError);
        await expect(run(request, -1)).rejects.toThrow(RangeError);
    });

    test("rejects a run before the first run of the new request", async () => {
        fetch.mockResolvedValueOnce(json(200, `{"results":[],"error":{"at":0,"message":"No","types":[]}}`))
            .mockResolvedValueOnce(json(200, `{"results":[{}]}`));
        const request = await call(null, "k3f9a", three({ saved: 0, title: "Milk" }));
        await run(request, 2);

        await expect(run(request, 1)).rejects.toThrow("The run 1 comes after the run 2");
    });
});

describe("status of the handler of a call", () => {
    test("gets the failure of a run, also when the handler catches it", async () => {
        answer(200, FAILED);
        const status = new HandlerStatus("add");
        const request = await call(status, "k3f9a", runs("Milk"));

        expect(status.failed()).toBe(false);
        await run(request, 1).catch(() => {});

        expect(status.error()).toBe("Too long");
        expect(status.failedWith("app.ValidationException")).toBe(true);
    });

    test("gets the failure of the transport", async () => {
        fetch.mockRejectedValue(new TypeError("Failed to fetch"));
        const status = new HandlerStatus("add");
        const request = await call(status, "k3f9a", runs("Milk"));

        await run(request, 0).catch(() => {});

        expect(status.error()).toBe("No connection to the server");
        expect(status.failedWith("ua.danyazero.obsession.api.action.TransportException")).toBe(true);
    });

    test("gets the failure of a run in the new request", async () => {
        fetch.mockResolvedValueOnce(json(200, `{"results":[],"error":{"at":0,"message":"No","types":${JSON.stringify(INVALID)}}}`))
            .mockResolvedValueOnce(json(200, `{"results":[],"error":{"at":0,"message":"Again","types":${JSON.stringify(INVALID)}}}`));
        const status = new HandlerStatus("add");
        const request = await call(status, "k3f9a", runs("Milk"));

        await run(request, 0).catch(() => {});
        await run(request, 1).catch(() => {});

        expect(status.error()).toBe("Again");
    });

    test("is not changed by a run that the server did", async () => {
        answer(200, FAILED);
        const status = new HandlerStatus("add");
        const request = await call(status, "k3f9a", runs("Milk"));

        await run(request, 0);

        expect(status.failed()).toBe(false);
    });
});
