// @vitest-environment happy-dom
import {afterEach, beforeEach, expect, test, vi} from "vitest";
import type {HydrationError} from "../src/page.ts";
import type {UnitFunction} from "../src/bind.ts";
import {start} from "../src/start.ts";
import {descriptor} from "../src/descriptor.ts";

const PAGE = `<template id="o:failure-page"><main><h1>The page cannot be shown</h1><p>Incident: <code>7f3c</code></p></main></template>`;
const SCRIPT = `<script type="module" src="/_obsession/k3f9a.js"></script>`;

let errors: HydrationError[];

beforeEach(() => {
    errors = [];
    vi.spyOn(console, "error").mockImplementation(() => {
    });
});

afterEach(() => {
    vi.restoreAllMocks();
});

function run(html: string) {
    document.body.innerHTML = html;
    const unit = vi.fn<UnitFunction>();
    const stop = start(descriptor(0, ""), unit, {onError: (error) => {
        if (error.kind === "hydration") errors.push(error);
    }});

    return {unit, stop};
}

function record(json: string) {
    return `<script type="application/json" id="o:failure">${json}</script>`;
}

test("shows the error page in place of the body, and does not bind the page", () => {
    const {unit, stop} = run(`<!--$k3f9a id=0 ref=0--><main><!--/-->`
        + record(`{"id":"7f3c","types":["java.lang.ArithmeticException","java.lang.RuntimeException"]}`) + PAGE + SCRIPT);

    expect(document.body.innerHTML).toBe(`<main><h1>The page cannot be shown</h1><p>Incident: <code>7f3c</code></p></main>`);
    expect(unit).not.toHaveBeenCalled();
    expect(stop).toBeTypeOf("function");
    expect(errors).toEqual([{
        kind: "hydration",
        message: "The render of the page failed on the server",
        problems: [
            "The incident id is 7f3c",
            "The types of the exception are java.lang.ArithmeticException, java.lang.RuntimeException",
        ],
    }]);
});

test("shows the error page when the failure record is not valid, and reports the record", () => {
    run(`<!--$k3f9a id=0--><!--/-->` + record(`{"id":7}`) + PAGE);

    expect(document.body.querySelector("h1")?.textContent).toBe("The page cannot be shown");
    expect(errors.map((error) => error.message)).toEqual(["The render of the page failed on the server, and the failure record is not valid"]);
});

test("keeps the body when there is no error page, and reports it", () => {
    const html = `<!--$k3f9a id=0--><!--/-->` + record(`{"id":"7f3c","types":["java.lang.Exception"]}`);
    const {unit} = run(html);

    expect(document.body.innerHTML).toBe(html);
    expect(unit).not.toHaveBeenCalled();
    expect(errors).toEqual([{
        kind: "hydration",
        message: "The page shows no error page",
        problems: ["There is no template with the id o:failure-page"],
    }]);
});

test("binds the page as usual when there is no failure record", () => {
    const {unit} = run(`<!--$k3f9a id=0--><!--/-->` + PAGE);

    expect(unit).toHaveBeenCalledOnce();
    expect(errors).toEqual([]);
});
