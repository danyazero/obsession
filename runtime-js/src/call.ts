import { JavaException } from "./errors.ts";
import { parseJson, writeJson } from "./json.ts";
import type { HandlerStatus } from "./status.ts";

export interface Run {
    readonly action: string;
    readonly args: () => Record<string, unknown>;
    readonly writes?: readonly string[];
}

export interface RunResult {
    readonly value?: unknown;
    readonly set?: Readonly<Record<string, unknown>>;
}

export type Outcome =
    | { readonly kind: "done"; readonly results: readonly RunResult[] }
    | { readonly kind: "failed"; readonly results: readonly RunResult[]; readonly exception: JavaException }
    | { readonly kind: "lost"; readonly exception: JavaException };

export interface Call {
    readonly status: HandlerStatus | null;
    readonly hash: string;
    readonly runs: readonly Run[];
    readonly outcome: Outcome;
    retry: Retry | null;
}

interface Retry {
    readonly from: number;
    readonly call: Call;
}

export const TRANSPORT = Object.freeze([
    "ua.danyazero.obsession.api.action.TransportException",
    "java.lang.RuntimeException",
    "java.lang.Exception",
    "java.lang.Throwable",
]);

const NOT_JSON = Symbol("not JSON");

export async function call(status: HandlerStatus | null, hash: string, runs: readonly Run[]): Promise<Call> {
    return { status, hash, runs, outcome: await send(hash, runs), retry: null };
}

export async function run(request: Call, index: number): Promise<RunResult> {
    if (!Number.isInteger(index) || index < 0 || index >= request.runs.length) {
        throw new RangeError(`The request has no run ${index}`);
    }

    const { outcome } = request;
    if (outcome.kind === "lost") throw failed(request, outcome.exception);
    if (outcome.kind === "done" || index < outcome.results.length) return outcome.results[index];
    if (index === outcome.results.length) throw failed(request, outcome.exception);

    if (request.retry === null) {
        request.retry = { from: index, call: await call(request.status, request.hash, request.runs.slice(index)) };
    }
    const { from, call: retry } = request.retry;
    if (index < from) throw new RangeError(`The run ${index} comes after the run ${from}`);
    return run(retry, index - from);
}

function failed(request: Call, exception: JavaException): JavaException {
    request.status?.fail(exception);
    return exception;
}

async function send(hash: string, runs: readonly Run[]): Promise<Outcome> {
    const endpoint = document.querySelector('meta[name="o:actions"]')?.getAttribute("content");
    if (endpoint === null || endpoint === undefined) return lost("The page has no address of the actions");

    const body = writeJson({ runs: payload(runs) });
    const init = { method: "POST", headers: { "Content-Type": "application/json" }, body };
    const response = await fetch(`${endpoint}/${hash}`, init).catch(() => null);
    if (response === null) return lost("No connection to the server");
    if (response.status !== 200) return lost(`The server answered with the status ${response.status}`);

    const json: unknown = await response.text().then(parseJson).catch(() => NOT_JSON);
    if (json === NOT_JSON) return lost("The server sent no JSON");
    return read(json, runs.length) ?? lost("The server sent a response that has a wrong form");
}

function payload(runs: readonly Run[]) {
    const written = new Set<string>();
    return runs.map(run => {
        const args = Object.fromEntries(Object.entries(run.args())
            .filter(([key]) => !written.has(key)));
        run.writes?.forEach(key => written.add(key));

        return { action: run.action, args };
    });
}

function read(json: unknown, size: number): Outcome | null {
    if (!isObject(json) || !Array.isArray(json.results) || !json.results.every(isObject)) return null;

    const results = json.results as RunResult[];
    if (json.error === undefined) return results.length === size ? { kind: "done", results } : null;

    const error = json.error;
    if (!isObject(error) || error.at !== results.length || error.at >= size) return null;
    if (error.message !== null && typeof error.message !== "string") return null;
    if (!Array.isArray(error.types) || !error.types.every(type => typeof type === "string")) return null;

    const exception = new JavaException(error.message, error.types, error.details);
    return { kind: "failed", results, exception };
}

function lost(message: string): Outcome {
    return { kind: "lost", exception: new JavaException(message, TRANSPORT) };
}

function isObject(value: unknown): value is Record<string, unknown> {
    return typeof value === "object" && value !== null && !Array.isArray(value);
}
