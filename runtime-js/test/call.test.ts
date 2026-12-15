// @vitest-environment happy-dom
import { afterEach, beforeEach, describe, expect, test, vi } from "vitest";
import { call, TRANSPORT } from "../src/call.ts";
import { caught, JavaException } from "../src/errors.ts";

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

function answer(status: number, body: string) {
    fetch.mockResolvedValue(new Response(body, { status, headers: { "Content-Type": "application/json" } }));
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

        const result = await call("k3f9a", runs("Milk"));

        expect(fetch).toHaveBeenCalledOnce();
        const [url, init] = fetch.mock.calls[0];
        expect(url).toBe("/app/_obsession/actions/k3f9a");
        expect(init.method).toBe("POST");
        expect(init.headers).toEqual({ "Content-Type": "application/json" });
        expect(JSON.parse(init.body)).toEqual({ runs: [{ action: "add", args: { title: "Milk" } }, { action: "add.2", args: {} }] });
        expect(result.hash).toBe("k3f9a");
        expect(result.outcome).toEqual({ kind: "done", results: [{ set: { saved: 7 } }, {}] });
    });

    test("calculates the arguments when it sends the request", async () => {
        answer(200, `{"results":[{}]}`);
        let title = "Milk";
        const pending = call("k3f9a", [{ action: "add", args: () => ({ title }) }]);
        title = "Bread";
        await pending;

        expect(JSON.parse(fetch.mock.calls[0][1].body).runs[0].args).toEqual({ title: "Milk" });
    });

    test("gives the exception of the run that failed", async () => {
        answer(200, `{"results":[],"error":{"at":0,"incident":"7f3c","message":"Too long","types":${JSON.stringify(INVALID)},"details":{"field":"title"}}}`);

        const { outcome } = await call("k3f9a", runs("Milk"));

        expect(outcome.kind).toBe("failed");
        if (outcome.kind !== "failed") return;
        expect(outcome.results).toEqual([]);
        expect(outcome.exception).toBeInstanceOf(JavaException);
        expect(outcome.exception.message).toBe("Too long");
        expect(outcome.exception.types).toEqual(INVALID);
        expect(outcome.exception.details).toEqual({ field: "title" });
    });

    test("gives an empty message if the exception has none", async () => {
        answer(200, `{"results":[{}],"error":{"at":1,"message":null,"types":["java.lang.IllegalStateException"]}}`);

        const { outcome } = await call("k3f9a", runs("Milk"));

        expect(outcome.kind === "failed" && outcome.exception.message).toBe("");
    });
});

describe("a failure of the transport", () => {
    async function lost(): Promise<JavaException> {
        const { outcome } = await call("k3f9a", runs("Milk"));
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
