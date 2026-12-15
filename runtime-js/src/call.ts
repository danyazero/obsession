import { JavaException } from "./errors.ts";

export interface Run {
    readonly action: string;
    readonly args: () => Record<string, unknown>;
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
    readonly hash: string;
    readonly runs: readonly Run[];
    readonly outcome: Outcome;
}

export const TRANSPORT = Object.freeze([
    "ua.danyazero.obsession.api.action.TransportException",
    "java.lang.RuntimeException",
    "java.lang.Exception",
    "java.lang.Throwable",
]);

const NOT_JSON = Symbol("not JSON");

export async function call(hash: string, runs: readonly Run[]): Promise<Call> {
    return { hash, runs, outcome: await send(hash, runs) };
}

async function send(hash: string, runs: readonly Run[]): Promise<Outcome> {
    const endpoint = document.querySelector('meta[name="o:actions"]')?.getAttribute("content");
    if (endpoint === null || endpoint === undefined) return lost("The page has no address of the actions");

    const body = JSON.stringify({ runs: runs.map(run => ({ action: run.action, args: run.args() })) });
    const init = { method: "POST", headers: { "Content-Type": "application/json" }, body };
    const response = await fetch(`${endpoint}/${hash}`, init).catch(() => null);
    if (response === null) return lost("No connection to the server");
    if (response.status !== 200) return lost(`The server answered with the status ${response.status}`);

    const json: unknown = await response.json().catch(() => NOT_JSON);
    if (json === NOT_JSON) return lost("The server sent no JSON");
    return read(json, runs.length) ?? lost("The server sent a response that has a wrong form");
}

function read(json: unknown, size: number): Outcome | null {
    if (!isObject(json) || !Array.isArray(json.results) || !json.results.every(isObject)) return null;

    const results = json.results as RunResult[];
    if (json.error === undefined) return results.length === size ? { kind: "done", results } : null;

    const error = json.error;
    if (!isObject(error) || error.at !== results.length || error.at >= size) return null;
    if (error.message !== null && typeof error.message !== "string") return null;
    if (!Array.isArray(error.types) || !error.types.every(type => typeof type === "string")) return null;

    const exception = new JavaException(error.message ?? "", error.types, error.details);
    return { kind: "failed", results, exception };
}

function lost(message: string): Outcome {
    return { kind: "lost", exception: new JavaException(message, TRANSPORT) };
}

function isObject(value: unknown): value is Record<string, unknown> {
    return typeof value === "object" && value !== null && !Array.isArray(value);
}
