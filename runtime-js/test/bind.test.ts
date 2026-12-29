// @vitest-environment happy-dom
import {computed, signal} from "alien-signals";
import {afterEach, beforeEach, describe, expect, test, vi} from "vitest";
import {type HandlerError, type HydrationError, type Item, type PageError, type UnitFunction} from "../src/bind.ts";
import {start} from "../src/start.ts";
import {type Descriptor, descriptor} from "../src/descriptor.ts";
import {delegateEvents, fragment, listen, template, text} from "../src/dom.ts";
import type {Signal} from "../src/signals.ts";
import {field, itemPlace, type ListState, listState} from "../src/list-state.ts";
import {query, reversed} from "../src/query.ts";
import {JavaException, nonNull} from "../src/errors.ts";

let errors: HydrationError[];
let failures: HandlerError[];
let stop: (() => void) | undefined;

beforeEach(() => {
    errors = [];
    failures = [];
    vi.spyOn(console, "error").mockImplementation(() => {
    });
    vi.spyOn(console, "warn").mockImplementation(() => {
    });
});

afterEach(() => {
    stop?.();
    stop = undefined;
    vi.restoreAllMocks();
});

function run(html: string, d: Descriptor, fn: UnitFunction) {
    stop?.();
    document.body.innerHTML = html;
    stop = start(d, fn, {onError: report});

    return stop;
}

function report(error: PageError) {
    if (error.kind === "hydration") {
        errors.push(error);
    } else if (error.kind === "handler") {
        failures.push(error);
    }
}

function block(json: string) {
    return `<script type="application/json" id="o:state">${json}</script>`;
}

describe("binding of the page", () => {
    test("gives a unit the list state", () => {
        let tasks: ListState<number> | undefined;
        run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), (u) => {
            tasks = u.listState([1]);
        });

        expect(tasks!()).toEqual([1]);
    });

    test("gives a unit a queue that discards the calls that wait when the unit stops", async () => {
        let queued: ((n: number) => Promise<unknown>) | undefined;
        const done: number[] = [];
        let open!: () => void;
        const first = new Promise<void>(resolve => open = resolve);
        const stop = run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), (u) => {
            queued = u.queue()(null, async (n: number) => {
                if (n === 1) await first;
                done.push(n);
            });
        });

        const one = queued!(1);
        const two = queued!(2);
        await Promise.resolve();
        stop();
        open();
        await Promise.all([one, two]);

        expect(done).toEqual([1]);
    });

    test("reports a failure of a server handler to onError", async () => {
        let save: (() => Promise<void>) | undefined;
        const error = new TypeError("x is undefined");
        run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), (u) => {
            const queue = u.queue();
            save = queue(queue.status("save"), async () => {
                throw error;
            });
        });

        await save!();

        expect(failures).toEqual([{kind: "handler", handler: "save", error}]);
        expect(errors).toEqual([]);
    });

    test("gives a unit a computed value that the unit owns", () => {
        const source = signal(2);
        let runs = 0;
        const inner = computed(() => {
            runs++;
            return source();
        });
        let double: (() => number) | undefined;
        const stop = run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), (u) => {
            double = u.computed(() => inner() * 2);
        });

        expect(double!()).toBe(4);
        stop();
        inner();

        expect(runs).toBe(2);
    });

    test("gives the root unit its elements, its state and its props", () => {
        let seen: unknown[] = [];
        const U_k3f9a: UnitFunction = (u, p, s) => {
            seen = [u.el[0].textContent, s.count, p.title()];
        };

        run(`<!--$k3f9a id=0 ref=1--><button o:id="0">n=3</button><!--/-->${block(`{"1":{"s":{"count":3},"p":{"title":"Hi"}}}`)}`,
            descriptor(1, ""), U_k3f9a);

        expect(errors).toEqual([]);
        expect(seen).toEqual(["n=3", 3, "Hi"]);
    });

    test("gives a unit the numbers of the state block that JSON does not have", () => {
        let seen: unknown[] = [];
        const U_k3f9a: UnitFunction = (_, p, s) => {
            seen = [s.rate, s.name, p.limits()];
        };

        run(`<!--$k3f9a id=0 ref=0--><!--/-->${block(`{"0":{"s":{"rate":{"$double":"NaN"},"name":"NaN"},"p":{"limits":[{"$double":"-Infinity"}]}}}`)}`,
            descriptor(0, ""), U_k3f9a);

        expect(errors).toEqual([]);
        expect(seen).toEqual([NaN, "NaN", [-Infinity]]);
    });

    test("gives each unit the same object for a shared constant", () => {
        const seen: unknown[] = [];
        const U_h77c1: UnitFunction = (u) => {
            seen.push(u.constant("app.Forms#EMAIL"));
        };
        const U_k3f9a: UnitFunction = (u) => {
            seen.push(u.constant("app.Forms#EMAIL"));
            u.component(0, descriptor(0, ""), U_h77c1);
        };

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><i></i><!--/--><!--/-->${block(`{"c":{"app.Forms#EMAIL":{"max":{"$double":"Infinity"}}}}`)}`,
            descriptor(0, "c"), U_k3f9a);

        expect(errors).toEqual([]);
        expect(seen[0]).toEqual({max: Infinity});
        expect(seen[1]).toBe(seen[0]);
    });

    test("gives a shared constant that is null, and rejects a constant that the page does not have", () => {
        let hint: unknown;
        let missing: (() => unknown) | undefined;
        run(`<!--$k3f9a id=0--><!--/-->${block(`{"c":{"app.Forms#HINT":null}}`)}`, descriptor(0, ""), (u) => {
            hint = u.constant("app.Forms#HINT");
            missing = () => u.constant("app.Forms#EMAIL");
        });

        expect(hint).toBeNull();
        expect(missing).toThrow("The state block has no constant 'app.Forms#EMAIL'");
    });

    test("rejects a shared constant when the page has no state block", () => {
        run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), (u) => {
            u.constant("app.Forms#EMAIL");
        });

        expect(errors.flatMap(error => error.problems)).toEqual(["Error: The state block has no constant 'app.Forms#EMAIL'"]);
    });

    test("gives the shared constants to the init of a unit", () => {
        let state: unknown;
        const init = descriptor(0, "", undefined, (z, u) => ({limits: u.constant("app.Forms#LIMITS"), ...z}));
        run(`<!--$k3f9a id=0--><!--/-->${block(`{"c":{"app.Forms#LIMITS":[1,2]}}`)}`, init, (_, __, s) => {
            state = s;
        });

        expect(state).toEqual({limits: [1, 2]});
    });

    test("keeps the effects of the units until the page is disposed", () => {
        const count = signal(0);
        let runs = 0;
        const U_k3f9a: UnitFunction = (u) => {
            u.effect(() => {
                count();
                runs++;
            });
        };

        const dispose = run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), U_k3f9a);
        count(1);
        dispose();
        count(2);

        expect(runs).toBe(2);
    });

    test("binds a child unit after its parent, with the props from the parent", () => {
        const order: string[] = [];
        const U_h77c1: UnitFunction = (u, p) => {
            order.push(`child ${p.label()} ${u.el[0].localName}`);
        };
        const U_k3f9a: UnitFunction = (u) => {
            order.push("parent");
            u.component(0, descriptor(1, ""), U_h77c1, {label: () => "x"});
        };

        run(`<!--$k3f9a id=0--><div><!--$h77c1 id=0--><b o:id="0"></b><!--/--></div><!--/-->`, descriptor(0, "c"), U_k3f9a);

        expect(errors).toEqual([]);
        expect(order).toEqual(["parent", "child x b"]);
    });

    test("uses the default values when the state block has no record of the unit", () => {
        let seen: unknown;
        const U_k3f9a: UnitFunction = (_, __, s) => {
            seen = s;
        };

        run(`<!--$k3f9a id=0 ref=4--><!--/-->${block(`{}`)}`, descriptor(0, "", undefined, (z) => ({count: 5, ...z})), U_k3f9a);

        expect(errors).toEqual([]);
        expect(seen).toEqual({count: 5});
        expect(console.warn).toHaveBeenCalledOnce();
    });

    test("keeps a dynamic text up to date until the page is disposed", () => {
        const count = signal(3);
        const U_k3f9a: UnitFunction = (u) => {
            u.text(0, () => "n=" + count());
        };

        const dispose = run(`<!--$k3f9a id=0--><p>a<!--$ id=0-->n=3<!--/-->b</p><!--/-->`, descriptor(0, "t"), U_k3f9a);
        const node = document.querySelector("p")!.childNodes[2];
        count(5);
        dispose();
        count(6);

        expect(errors).toEqual([]);
        expect(document.querySelector("p")!.childNodes[2]).toBe(node);
        expect(document.body.innerHTML).toBe(`<!--$k3f9a id=0--><p>a<!--$ id=0-->n=5<!--/-->b</p><!--/-->`);
    });
});

describe("address check", () => {
    test("keeps a unit static when its markup does not agree with its descriptor", () => {
        let bound = false;
        const U_k3f9a: UnitFunction = () => {
            bound = true;
        };

        run(`<!--$k3f9a id=0--><a o:id="0"></a><!--/-->`, descriptor(2, ""), U_k3f9a);

        expect(bound).toBe(false);
        expect(errors).toEqual([{
            kind: "hydration",
            message: "The unit U_k3f9a at <!--$k3f9a id=0--> stays static",
            problems: ["There is no element with the o:id 1"],
        }]);
    });

    test("keeps the parent static when a child boundary has no close", () => {
        const U_k3f9a = vi.fn<UnitFunction>();

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><!--/-->`, descriptor(0, "c"), U_k3f9a);

        expect(U_k3f9a).not.toHaveBeenCalled();
        expect(errors.map((error) => error.message)).toContainEqual(expect.stringMatching(/at <!--\$k3f9a id=0--> stays static$/));
    });
});

describe("error policy", () => {

    test("keeps the parent bound when its function asks for a dynamic text that its descriptor does not have", () => {
        let bound = false;
        const U_k3f9a: UnitFunction = (u) => {
            u.text(1, () => "x");
            bound = true;
        };

        run(`<!--$k3f9a id=0--><!--$ id=0--><!--/--><!--/-->`, descriptor(0, "t"), U_k3f9a);

        expect(bound).toBe(true);
        expect(errors.map((error) => error.message)).toEqual(["The unit U_k3f9a at <!--$k3f9a id=0--> has no dynamic text with the id 1"]);
    });

    test("keeps the parent bound when a child unit fails", () => {
        const U_h77c1 = vi.fn<UnitFunction>();
        let bound = false;
        const U_k3f9a: UnitFunction = (u) => {
            u.component(0, descriptor(1, ""), U_h77c1);
            bound = true;
        };

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><p></p><!--/--><!--/-->`, descriptor(0, "c"), U_k3f9a);

        expect(bound).toBe(true);
        expect(U_h77c1).not.toHaveBeenCalled();
        expect(errors.map((error) => error.message)).toEqual([expect.stringMatching(/at <!--\$h77c1 id=0--> stays static$/)]);
    });

    test("keeps the parent bound when its function asks for a component that its descriptor does not have", () => {
        const U_h77c1 = vi.fn<UnitFunction>();
        let bound = false;
        const U_k3f9a: UnitFunction = (u) => {
            u.component(1, descriptor(0, ""), U_h77c1);
            bound = true;
        };

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><!--/--><!--/-->`, descriptor(0, "c"), U_k3f9a);

        expect(bound).toBe(true);
        expect(U_h77c1).not.toHaveBeenCalled();
        expect(errors.map((error) => error.message)).toEqual(["The unit U_k3f9a at <!--$k3f9a id=0--> has no component with the id 1"]);
    });

    test("does not start the page again on the same root until the first start is disposed", () => {
        const U_k3f9a = vi.fn<UnitFunction>();
        document.body.innerHTML = `<!--$k3f9a id=0--><!--/-->`;

        const first = start(descriptor(0, ""), U_k3f9a, {onError: report});
        start(descriptor(0, ""), U_k3f9a, {onError: report});
        first();
        stop = start(descriptor(0, ""), U_k3f9a, {onError: report});

        expect(U_k3f9a).toHaveBeenCalledTimes(2);
        expect(errors.map((error) => error.message)).toEqual(["The page is not started again"]);
    });

    test("keeps a unit static when its init fails, and the page can start again after the dispose", () => {
        let calls = 0;
        const U_k3f9a: UnitFunction = () => {
            calls++;
        };
        const broken = descriptor(0, "", undefined, () => {
            throw new Error("broken");
        });

        run(`<!--$k3f9a id=0--><!--/-->`, broken, U_k3f9a);
        run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), U_k3f9a);

        expect(calls).toBe(1);
        expect(errors).toEqual([{
            kind: "hydration",
            message: "The unit U_k3f9a at <!--$k3f9a id=0--> stays static, because its init failed",
            problems: ["Error: broken"],
        }]);
    });

    test("lets the page start again when its binding fails in an unexpected way", () => {
        const U_k3f9a = vi.fn<UnitFunction>();
        const broken = {
            elements: 0,
            get children(): string {
                throw new Error("broken");
            },
        };

        const first = run(`<!--$k3f9a id=0--><!--/-->`, broken, U_k3f9a);
        stop = start(descriptor(0, ""), U_k3f9a, {onError: report});

        expect(first).toBeTypeOf("function");
        expect(U_k3f9a).toHaveBeenCalledOnce();
        expect(errors).toEqual([{
            kind: "hydration",
            message: "The page stays static, because its binding failed",
            problems: ["Error: broken"],
        }]);
    });

    test("stops the effects of a unit whose function fails", () => {
        const count = signal(0);
        let runs = 0;
        const U_k3f9a: UnitFunction = (u) => {
            u.effect(() => {
                count();
                runs++;
            });
            throw new Error("broken");
        };

        run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), U_k3f9a);
        count(1);

        expect(runs).toBe(1);
        expect(errors[0].message).toBe("The unit U_k3f9a at <!--$k3f9a id=0--> stays static, because its function failed");
        expect(errors[0].problems).toEqual(["Error: broken"]);
    });

    test("stops an effect whose first run fails", () => {
        const count = signal(0);
        let runs = 0;
        const U_k3f9a: UnitFunction = (u) => {
            u.effect(() => {
                runs++;
                if (count() === 0) throw new Error("not ready");
            });
        };

        run(`<!--$k3f9a id=0--><!--/-->`, descriptor(0, ""), U_k3f9a);
        count(1);

        expect(runs).toBe(1);
        expect(errors[0].problems).toEqual(["Error: not ready"]);
    });

    test("keeps all units with state static and reports one error when the state block is not valid", () => {
        const U_h77c1 = vi.fn<UnitFunction>();
        const U_k3f9a: UnitFunction = (u) => {
            u.component(0, descriptor(0, ""), U_h77c1);
            u.component(1, descriptor(0, ""), U_h77c1);
            u.component(2, descriptor(0, ""), U_h77c1);
        };

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0 ref=1--><i></i><!--/--><!--$h77c1 id=1 ref=2--><i></i><!--/--><!--$h77c1 id=2--><i></i><!--/--><!--/-->${block(`{"1":`)}`,
            descriptor(0, "ccc"), U_k3f9a);

        expect(U_h77c1).toHaveBeenCalledOnce();
        expect(errors.map((error) => error.message)).toEqual(["The units with state stay static, because the state block is not valid"]);
    });

    test("reports the problems of the markup that no unit holds", () => {
        const U_k3f9a = vi.fn<UnitFunction>();

        run(`<!--$k3f9a id=0--><!--/--><!--&h77c1 id=1--><!--/-->`, descriptor(0, ""), U_k3f9a);

        expect(U_k3f9a).toHaveBeenCalledOnce();
        expect(errors.map((error) => error.message)).toEqual(["The markup of the page has problems"]);
    });

    test.each([
        ["no root boundary", `<p></p>`, "There is no root boundary with the id 0"],
        ["root boundary that is not a component", `<!--$ id=0--><!--/-->`, "is not a component"],
    ])("keeps the page static when it has a %s", (_, html, problem) => {
        const U_k3f9a = vi.fn<UnitFunction>();

        run(html, descriptor(0, ""), U_k3f9a);

        expect(U_k3f9a).not.toHaveBeenCalled();
        expect(errors[0].message).toBe("The page stays static");
        expect(errors[0].problems.join("\n")).toContain(problem);
    });

    test("writes each error to the console", () => {
        run(`<p></p>`, descriptor(0, ""), () => {
        });

        expect(console.error).toHaveBeenCalledWith("The page stays static\n  There is no root boundary with the id 0");
    });
});

describe("component that the browser creates", () => {
    const html = `<!--$k3f9a id=0 ref=0--><div><!--$ id=0--><!--/--></div><!--/-->${block(`{"0":{"s":{"open":false}}}`)}`;

    test("is cloned from its template into the empty pair, and gets its first state from init and the seeds", () => {
        const open = signal(false);
        let seen: unknown[] = [];
        const D_h77c1 = descriptor(1, "", template(`<button o:id="0">+</button>`), (z) => ({ count: 0, step: 1, ...z }));
        const U_h77c1: UnitFunction = (u, p, s) => { seen = [u.el[0].localName, s.count, s.step, p.label()]; };
        const D_t = descriptor(0, "c", fragment(`<!--$h77c1 id=0--><!--/-->`));
        const U_t: UnitFunction = (u) => u.component(0, D_h77c1, U_h77c1, { label: () => "Add" }, { count: 5 });
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => open(), D_t, U_t, null, null);

        run(html, descriptor(0, "s"), U_k3f9a);
        open(true);

        expect(errors).toEqual([]);
        expect(document.querySelector("div")!.innerHTML).toBe(`<!--$ id=0--><!--$h77c1 id=0--><button o:id="0">+</button><!--/--><!--/-->`);
        expect(seen).toEqual(["button", 5, 1, "Add"]);
    });

    test("stays empty and is reported when its descriptor has no template", () => {
        const open = signal(false);
        const D_t = descriptor(0, "c", fragment(`<!--$h77c1 id=0--><!--/-->`));
        const U_t: UnitFunction = (u) => u.component(0, descriptor(0, ""), () => {});
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => open(), D_t, U_t, null, null);

        run(html, descriptor(0, "s"), U_k3f9a);
        open(true);

        expect(errors.map((it) => it.message)).toEqual([expect.stringContaining("A unit at <!--$h77c1 id=0--> stays empty")]);
    });
});

describe("slot", () => {
    const D_h77c1 = descriptor(0, "");
    const U_h77c1: UnitFunction = (u, p) => u.slot(0, p.body);

    test("binds the content that the server wrote in place, in the record of the caller", () => {
        const count = signal(0);
        let bound: Element | undefined;
        const D_o1 = descriptor(1, "");
        const U_o1: UnitFunction = (u) => {
            bound = u.el[0];
            u.effect(() => { u.el[0].textContent = `n=${count()}`; });
        };
        const U_k3f9a: UnitFunction = (u) => u.component(0, D_h77c1, U_h77c1, { body: u.content(1, D_o1, U_o1) });

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><section><!--&k3f9a id=1--><b o:id="0">n=0</b><!--/--></section><!--/--><!--/-->`,
            descriptor(0, "co"), U_k3f9a);
        count(1);

        expect(errors).toEqual([]);
        expect(bound).toBe(document.querySelector("b"));
        expect(bound!.textContent).toBe("n=1");
    });

    test("keeps a content that is one dynamic text up to date in the same text node", () => {
        const count = signal(0);
        const U_k3f9a: UnitFunction = (u) => u.component(0, D_h77c1, U_h77c1, { body: u.textContent(1, () => `n=${count()}`) });

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><p><!--&k3f9a id=1-->n=0<!--/--></p><!--/--><!--/-->`, descriptor(0, "co"), U_k3f9a);
        const node = document.querySelector("p")!.childNodes[1];
        count(2);

        expect(errors).toEqual([]);
        expect(document.querySelector("p")!.childNodes[1]).toBe(node);
        expect(node.textContent).toBe("n=2");
    });

    test("clones the content into the empty pair of a wrapper that the browser creates", () => {
        const open = signal(false);
        const bound: string[] = [];
        const D_ph77c1 = descriptor(0, "", template(`<section><!--& s=0--><!--/--></section>`));
        const D_o1 = descriptor(1, "", template(`<b o:id="0">n</b>`));
        const U_o1: UnitFunction = (u) => { bound.push(u.el[0].localName); };
        const D_t = descriptor(0, "co", fragment(`<!--$h77c1 id=0--><!--/-->`));
        const U_t: UnitFunction = (u) => u.component(0, D_ph77c1, U_h77c1, { body: u.content(1, D_o1, U_o1) });
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => open(), D_t, U_t, null, null);

        run(`<!--$k3f9a id=0--><div><!--$ id=0--><!--/--></div><!--/-->`, descriptor(0, "s"), U_k3f9a);
        open(true);

        expect(errors).toEqual([]);
        expect(document.querySelector("div")!.innerHTML)
            .toBe(`<!--$ id=0--><!--$h77c1 id=0--><section><!--& s=0--><b o:id="0">n</b><!--/--></section><!--/--><!--/-->`);
        expect(bound).toEqual(["b"]);
    });

    test("lives in the branch of the wrapper that shows it, and comes back from its template", () => {
        const open = signal(true);
        const count = signal(0);
        let runs = 0;
        const D_o1 = descriptor(1, "", template(`<b o:id="0">n</b>`));
        const U_o1: UnitFunction = (u) => { u.effect(() => { count(); runs++; }); };
        const D_t = descriptor(0, "", fragment(`<!--& s=0--><!--/-->`));
        const U_h77c1: UnitFunction = (u, p) => u.show(0, () => open(), D_t, (b) => b.slot(0, p.body), null, null);
        const U_k3f9a: UnitFunction = (u) => u.component(0, descriptor(0, "s"), U_h77c1, { body: u.content(1, D_o1, U_o1) });

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><section><!--$ id=0--><!--&k3f9a id=1--><b o:id="0">n</b><!--/--><!--/--></section><!--/--><!--/-->`,
            descriptor(0, "co"), U_k3f9a);
        open(false);
        count(1);
        expect(runs).toBe(1);
        open(true);
        count(2);

        expect(errors).toEqual([]);
        expect(document.querySelector("section")!.innerHTML).toBe(`<!--$ id=0--><!--& s=0--><b o:id="0">n</b><!--/--><!--/-->`);
        expect(runs).toBe(3);
    });

    test("is reported when the content has no place", () => {
        const U_k3f9a: UnitFunction = (u) => u.component(0, D_h77c1, U_h77c1, { body: u.content(1, descriptor(0, ""), () => {}) });

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><section></section><!--/--><!--/-->`, descriptor(0, "co"), U_k3f9a);

        expect(errors.map((it) => it.message)).toEqual([expect.stringContaining("The slot content with the id 1 at <!--$k3f9a id=0--> has no place")]);
    });

    test("is reported when the wrapper gets no content", () => {
        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><section></section><!--/--><!--/-->`, descriptor(0, "c"), (u) => u.component(0, D_h77c1, U_h77c1));

        expect(errors.map((it) => it.message)).toEqual([expect.stringContaining("has no content for the slot with the id 0")]);
    });

    test("keeps the caller bound when its function asks for a slot content that its descriptor does not have", () => {
        let content: unknown;
        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><!--/--><!--/-->`, descriptor(0, "c"), (u) => { content = u.content(0, descriptor(0, ""), () => {}); });

        expect(content).toBeNull();
        expect(errors.map((it) => it.message)).toEqual([expect.stringContaining("has no slot content with the id 0")]);
    });
});

describe("condition", () => {
    const html = (open: boolean, branch: string) =>
        `<!--$k3f9a id=0 ref=0--><div><!--$ id=0-->${branch}<!--/--></div><!--/-->${block(`{"0":{"s":{"open":${open}}}}`)}`;

    test("binds the branch that the server wrote, without a new node", () => {
        let bound: Element | undefined;
        const D_t = descriptor(1, "", template(`<p o:id="0">yes</p>`));
        const U_t: UnitFunction = (u) => { bound = u.el[0]; };
        const U_k3f9a: UnitFunction = (u, p, s) => {
            const open = signal(s.open);
            u.show(0, () => open(), D_t, U_t, null, null);
        };

        run(html(true, `<p o:id="0">yes</p>`), descriptor(0, "s"), U_k3f9a);

        expect(errors).toEqual([]);
        expect(bound).toBe(document.querySelector("p"));
    });

    test("replaces the branch from its template when the condition changes, and stops the effects of the old branch", () => {
        const open = signal(true);
        const bound: string[] = [];
        let runs = 0;
        const D_t = descriptor(1, "", template(`<p o:id="0">yes</p>`));
        const U_t: UnitFunction = (u) => {
            bound.push(u.el[0].localName);
            u.effect(() => { open(); runs++; });
        };
        const D_f = descriptor(0, "", fragment(`no<b>!</b>`));
        const U_f: UnitFunction = () => { bound.push("false"); };
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => open(), D_t, U_t, D_f, U_f);

        run(html(true, `<p o:id="0">yes</p>`), descriptor(0, "s"), U_k3f9a);
        open(false);
        const div = document.querySelector("div")!;
        expect(div.innerHTML).toBe(`<!--$ id=0-->no<b>!</b><!--/-->`);
        open(true);

        expect(errors).toEqual([]);
        expect(div.innerHTML).toBe(`<!--$ id=0--><p o:id="0">yes</p><!--/-->`);
        expect(bound).toEqual(["p", "false", "p"]);
        expect(runs).toBe(2);
    });

    test("leaves the pair empty for a branch that has no root", () => {
        const open = signal(true);
        const D_t = descriptor(1, "", template(`<p o:id="0">yes</p>`));
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => open(), D_t, () => {}, null, null);

        run(html(true, `<p o:id="0">yes</p>`), descriptor(0, "s"), U_k3f9a);
        open(false);

        expect(errors).toEqual([]);
        expect(document.querySelector("div")!.innerHTML).toBe(`<!--$ id=0--><!--/-->`);
    });

    test("fills an empty pair from the template on the first run, in a branch that the browser creates", () => {
        const open = signal(false);
        const inner: string[] = [];
        const D_t_t0 = descriptor(1, "", template(`<i o:id="0">in</i>`));
        const U_t_t0: UnitFunction = (u) => { inner.push(u.el[0].localName); };
        const D_t = descriptor(0, "s", template(`<p><!--$ id=0--><!--/--></p>`));
        const U_t: UnitFunction = (u) => u.show(0, () => true, D_t_t0, U_t_t0, null, null);
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => open(), D_t, U_t, null, null);

        run(html(false, ``), descriptor(0, "s"), U_k3f9a);
        open(true);

        expect(errors).toEqual([]);
        expect(document.querySelector("div")!.innerHTML).toBe(`<!--$ id=0--><p><!--$ id=0--><i o:id="0">in</i><!--/--></p><!--/-->`);
        expect(inner).toEqual(["i"]);
    });

    test("reports a branch that the browser must create but that has no template", () => {
        const open = signal(false);
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => open(), descriptor(0, ""), () => {}, null, null);

        run(html(false, ``), descriptor(0, "s"), U_k3f9a);
        open(true);

        expect(errors.map((it) => it.problems)).toEqual([["The descriptor has no template"]]);
    });

    test("keeps the parent bound when its function asks for a condition that its descriptor does not have", () => {
        const U_k3f9a: UnitFunction = (u) => u.show(0, () => true, null, null, null, null);

        run(`<!--$k3f9a id=0--><!--$h77c1 id=0--><!--/--><!--/-->`, descriptor(0, "c"), U_k3f9a);

        expect(errors.map((it) => it.message)).toEqual([expect.stringContaining("has no condition with the id 0")]);
    });
});
describe("list", () => {
    type Task = { id: number, title: string };
    const html = (rows: string) => `<!--$k3f9a id=0--><ul><!--$ id=0-->${rows}<!--/--></ul><!--/-->`;
    const row = (key: string, title: string) => `<!--$ k=${key}--><li o:id="0">${title}</li><!--/-->`;
    const D_i = descriptor(1, "", template(`<li o:id="0"></li>`));
    const tick = signal(0);
    let bound: string[];
    let alive: string[];
    const U_i: UnitFunction = (u, task$) => {
        bound.push(task$.value().title);
        u.effect(() => text(u.el[0], task$.value().title));
        u.effect(() => {
            if (tick() > 0) alive.push(task$.value().title);
        });
    };
    const living = () => {
        alive = [];
        tick(tick() + 1);
        return alive.sort();
    };
    const ul = () => document.querySelector("ul")!;
    const items = () => [...ul().querySelectorAll("li")];

    beforeEach(() => {
        bound = [];
        alive = [];
    });

    function list(tasks: Signal<Task[]> | ListState<Task>, position = false, fn: UnitFunction = U_i) {
        return (u: Parameters<UnitFunction>[0]) => u.list(0, D_i, fn, () => tasks()!, (task: Task) => task.id, undefined, position);
    }

    test.each([
        ["directly", (u: Parameters<UnitFunction>[0], tasks: ListState<Task>) => () => nonNull(tasks())],
        ["through a computed value", (u: Parameters<UnitFunction>[0], tasks: ListState<Task>) => u.computed(() => query(nonNull(tasks()), [reversed]))],
    ])("a list that a condition checks for null is read %s only while it is not null", (_, source) => {
        const D_e = descriptor(0, "", template(`<p>search</p>`));
        const D_f = descriptor(0, "l", fragment(`<!--$ id=0--><!--/-->`));
        const tasks = listState<Task>(null);
        const U_f: UnitFunction = (u) => u.list(0, D_i, U_i, source(u, tasks), (task: Task) => task.id);
        run(`<!--$k3f9a id=0--><ul><!--$ id=0--><p>search</p><!--/--></ul><!--/-->`, descriptor(0, "s"),
            (u) => u.show(0, () => tasks() === null, D_e, () => {}, D_f, U_f));

        for (let i = 0; i < 2; i++) {
            tasks([{id: 1, title: "a"}]);
            expect(items().length).toBe(1);

            tasks([]);
            expect(ul().textContent).toBe("");

            tasks([{id: 2, title: "b"}]);
            tasks(null);
            expect(ul().textContent).toBe("search");
        }
        expect(errors).toEqual([]);
        expect(failures).toEqual([]);
    });

    test("a list that is a branch of a condition is bound from the server, and comes back when the condition changes", () => {
        const D_e = descriptor(0, "", template(`<p>none</p>`));
        const D_f = descriptor(0, "l", fragment(`<!--$ id=0--><!--/-->`));
        const U_f: UnitFunction = (u) => u.list(0, D_i, U_i, () => tasks(), (task: Task) => task.id);
        const tasks = signal([{id: 1, title: "a"}]);
        run(`<!--$k3f9a id=0--><ul><!--$ id=0--><!--$ id=0-->${row("1", "a")}<!--/--><!--/--></ul><!--/-->`, descriptor(0, "s"),
            (u) => u.show(0, () => tasks().length === 0, D_e, () => {}, D_f, U_f));
        const before = items();

        tasks([{id: 1, title: "a2"}]);
        expect(items()).toEqual(before);

        tasks([]);
        expect(ul().textContent).toBe("none");

        tasks([{id: 2, title: "b"}]);
        expect(ul().textContent).toBe("b");
        expect(bound).toEqual(["a", "b"]);
        expect(errors).toEqual([]);
    });

    test("binds the rows that the server wrote, by their keys, without new nodes", () => {
        const tasks = signal([{id: 1, title: "a"}, {id: 2, title: "b"}]);
        run(html(row("1", "a") + row("2", "b")), descriptor(0, "l"), list(tasks));
        const before = items();

        expect(errors).toEqual([]);
        expect(bound).toEqual(["a", "b"]);
        expect(items()).toEqual(before);
        expect(ul().innerHTML).toBe(`<!--$ id=0-->${row("1", "a")}${row("2", "b")}<!--/-->`);
    });

    test("stops a list whose source fails on its first run", () => {
        const sourceState = signal(0);
        let sourceRuns = 0;
        const source = () => {
            sourceRuns++;
            sourceState();
            throw new Error("source failed");
        };
        run(html(""), descriptor(0, "l"), (u) => u.list(0, D_i, U_i, source, (task: Task) => task.id));

        sourceState(1);

        expect(sourceRuns).toBe(1);
        expect(errors[0].problems).toEqual(["Error: source failed"]);
    });

    test("creates a row from the template for a new key, and removes the row of a removed key with its effects", () => {
        const tasks = signal([{id: 1, title: "a"}, {id: 2, title: "b"}]);
        run(html(row("1", "a") + row("2", "b")), descriptor(0, "l"), list(tasks));

        tasks([{id: 2, title: "b"}, {id: 3, title: "c"}]);

        expect(errors).toEqual([]);
        expect(ul().innerHTML).toBe(`<!--$ id=0-->${row("2", "b")}<li o:id="0">c</li><!--/-->`);
        expect(bound).toEqual(["a", "b", "c"]);
        expect(living()).toEqual(["b", "c"]);
    });

    test("moves the nodes of a moved key, and keeps its row", () => {
        const tasks = signal([{id: 1, title: "a"}, {id: 2, title: "b"}, {id: 3, title: "c"}]);
        run(html(row("1", "a") + row("2", "b") + row("3", "c")), descriptor(0, "l"), list(tasks));
        const [a, b, c] = items();

        tasks([{id: 3, title: "c"}, {id: 1, title: "a"}, {id: 2, title: "b"}]);

        expect(items()).toEqual([c, a, b]);
        expect(bound).toEqual(["a", "b", "c"]);
        expect(living()).toEqual(["a", "b", "c"]);
    });

    test("gives the row the new item that has its key", () => {
        const tasks = signal([{id: 1, title: "a"}]);
        run(html(row("1", "a")), descriptor(0, "l"), list(tasks));
        const [a] = items();

        tasks([{id: 1, title: "x"}]);

        expect(items()).toEqual([a]);
        expect(a.textContent).toBe("x");
        expect(bound).toEqual(["a"]);
    });

    test("has no position facets when the list does not ask for them", () => {
        const seen: unknown[] = [];
        run(html(row("1", "a")), descriptor(0, "l"), list(signal([{id: 1, title: "a"}]), false, (u, task$) => {
            seen.push(task$.index, task$.first, task$.last);
        }));

        expect(errors).toEqual([]);
        expect(seen).toEqual([undefined, undefined, undefined]);
    });

    test("updates the position facets when the rows move", () => {
        const tasks = signal([{id: 1, title: "a"}, {id: 2, title: "b"}]);
        const U_p: UnitFunction = (u, task$) => {
            u.effect(() => text(u.el[0], `${task$.index()} ${task$.first()} ${task$.last()}`));
        };
        run(html(row("1", "0 true false") + row("2", "1 false true")), descriptor(0, "l"), list(tasks, true, U_p));

        tasks([{id: 2, title: "b"}, {id: 1, title: "a"}, {id: 3, title: "c"}]);

        expect(items().map((it) => it.textContent)).toEqual(["0 true false", "1 false false", "2 false true"]);
    });

    test("derives the same key as the server for a repeated value", () => {
        const names = signal(["a", "a"]);
        const D_n = descriptor(1, "", template(`<li o:id="0"></li>`));
        const U_n: UnitFunction = (u, name$) => { u.effect(() => text(u.el[0], name$.value())); };
        run(html(row("a", "a") + row("a-1", "a")), descriptor(0, "l"), (u) => u.list(0, D_n, U_n, () => names(), (name) => name));
        const before = items();

        names(["a", "a", "a"]);

        expect(errors).toEqual([]);
        expect(items().slice(0, 2)).toEqual(before);
        expect(items()).toHaveLength(3);
    });

    test("removes a row that the server wrote but the source does not have", () => {
        run(html(row("1", "a") + row("9", "z")), descriptor(0, "l"), list(signal([{id: 1, title: "a"}])));

        expect(ul().innerHTML).toBe(`<!--$ id=0-->${row("1", "a")}<!--/-->`);
        expect(bound).toEqual(["a"]);
    });

    test("fills an empty list, and empties it again", () => {
        const tasks = signal<Task[]>([]);
        run(html(""), descriptor(0, "l"), list(tasks));

        tasks([{id: 1, title: "a"}, {id: 2, title: "b"}]);
        expect(ul().innerHTML).toBe(`<!--$ id=0--><li o:id="0">a</li><li o:id="0">b</li><!--/-->`);
        tasks([]);

        expect(ul().innerHTML).toBe(`<!--$ id=0--><!--/-->`);
        expect(living()).toEqual([]);
    });

    test("reports a row that the browser must create but that has no template", () => {
        const tasks = signal<Task[]>([]);
        run(html(""), descriptor(0, "l"), (u) => u.list(0, descriptor(1, ""), U_i, () => tasks(), (task: Task) => task.id));

        tasks([{id: 1, title: "a"}]);

        expect(errors.map((it) => it.message)).toEqual([expect.stringContaining("A unit at <!--$ id=0--> stays empty")]);
    });

    test("a row that is a component gets the slot contents of the caller, on the server and in the browser", () => {
        const D_c = descriptor(1, "", template(`<li o:id="0"><!--& s=0--><!--/--><!--& s=1--><!--/--></li>`));
        const U_c: UnitFunction = (u, p: any) => {
            u.slot(0, p.title);
            u.slot(1, p.body);
        };
        const D_s = descriptor(1, "", template(`<b o:id="0"></b>`));
        const U_row: UnitFunction = (u, p) => {
            const task$ = p as unknown as Item;
            const U_s: UnitFunction = (u) => { u.effect(() => text(u.el[0], (task$.value() as Task).id)); };
            U_c(u, {
                title: u.row!.textContent(1, () => (task$.value() as Task).title),
                body: u.row!.content(2, D_s, U_s),
            }, {});
        };
        const tasks = signal([{id: 1, title: "a"}]);
        run(html(`<!--$h1 k=1--><li o:id="0"><!--&k3f9a id=1-->old<!--/--><!--&k3f9a id=2--><b o:id="0">1</b><!--/--></li><!--/-->`), descriptor(0, "l"),
            (u) => u.list(0, D_c, U_row, () => tasks(), (task: Task) => task.id, undefined, true));

        tasks([{id: 1, title: "a"}, {id: 2, title: "b"}]);

        expect(errors).toEqual([]);
        expect(items().map((it) => it.textContent)).toEqual(["a1", "b2"]);
    });

    test("a row that is a component keeps its state from the server, and a new row gets its first state from init", () => {
        const D_c = descriptor(1, "", template(`<li o:id="0"></li>`), (z) => ({clicks: 0, ...z}));
        const seen: unknown[] = [];
        const U_c: UnitFunction = (u, p: any, s: any) => {
            seen.push([p.task().value().title, p.task().index(), s.clicks]);
            u.effect(() => text(u.el[0], p.task().value().title));
        };
        const U_row: UnitFunction = (u, task$, s) => U_c(u, {task: () => task$}, s);
        const tasks = signal([{id: 1, title: "a"}]);
        run(html(`<!--$h1 k=1 ref=1--><li o:id="0">a</li><!--/-->`) + block(`{"1":{"s":{"clicks":5}}}`), descriptor(0, "l"),
            (u) => u.list(0, D_c, U_row, () => tasks(), (task: Task) => task.id, undefined, true));

        tasks([{id: 1, title: "a"}, {id: 2, title: "b"}]);

        expect(errors).toEqual([]);
        expect(seen).toEqual([["a", 0, 5], ["b", 1, 0]]);
        expect(items().map((it) => it.textContent)).toEqual(["a", "b"]);
    });

    test("a row that is a component gets its seeds from its item once, and the state from the server wins", () => {
        const D_c = descriptor(1, "", template(`<li o:id="0"></li>`), (z) => ({label: "", ...z}));
        const seeded: unknown[] = [];
        const U_c: UnitFunction = (u, _p, s: any) => text(u.el[0], s.label);
        const seeds = (item: Item) => {
            seeded.push((item.value() as Task).title);
            return {label: (item.value() as Task).title + "!"};
        };
        const tasks = signal([{id: 1, title: "a"}]);
        run(html(`<!--$h1 k=1 ref=1--><li o:id="0">saved</li><!--/-->`) + block(`{"1":{"s":{"label":"saved"}}}`), descriptor(0, "l"),
            (u) => u.list(0, D_c, U_c, () => tasks(), (task: Task) => task.id, seeds, true));

        tasks([{id: 1, title: "a2"}, {id: 2, title: "b"}]);
        tasks([{id: 1, title: "a3"}, {id: 2, title: "b2"}]);

        expect(errors).toEqual([]);
        expect(seeded).toEqual(["a", "b"]);
        expect(items().map((it) => it.textContent)).toEqual(["saved", "b!"]);
    });

    test("a row whose seeds fail stays static, and the other rows of the list get their state", () => {
        const D_c = descriptor(1, "", template(`<li o:id="0"></li>`), (z) => ({label: "", ...z}));
        const U_c: UnitFunction = (u, _p, s: any) => text(u.el[0], s.label);
        const seeds = (item: Item) => {
            const task = item.value() as Task;
            if (task.id === 2) throw new Error("no label");
            return {label: task.title + "!"};
        };
        const tasks = signal<Task[]>([]);
        run(html(""), descriptor(0, "l"), (u) => u.list(0, D_c, U_c, () => tasks(), (task: Task) => task.id, seeds, true));

        tasks([{id: 1, title: "a"}, {id: 2, title: "b"}, {id: 3, title: "c"}]);

        expect(errors.map((error) => error.problems)).toEqual([["Error: no label"]]);
        expect(items().map((it) => it.textContent)).toEqual(["a!", "", "c!"]);
    });

    describe("actions of a row", () => {
        let rows: Record<string, any>;
        const U_a: UnitFunction = (u, task$) => {
            rows[task$.value().id] = task$;
            U_i(u, task$, {});
        };
        const two = () => listState([{id: 1, title: "a"}, {id: 2, title: "b"}]);
        const server = html(row("1", "a") + row("2", "b"));

        beforeEach(() => {
            rows = {};
        });

        test("patch changes fields of the item in its list, and the row keeps its nodes", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));
            const before = items();

            rows[1].patch({title: "x"});

            expect(tasks()).toEqual([{id: 1, title: "x"}, {id: 2, title: "b"}]);
            expect(items()).toEqual(before);
            expect(before[0].textContent).toBe("x");
        });

        test("replace puts the new item in the place of the old one", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));

            rows[2].replace({id: 2, title: "y"});

            expect(tasks()).toEqual([{id: 1, title: "a"}, {id: 2, title: "y"}]);
            expect(items().map((it) => it.textContent)).toEqual(["a", "y"]);
        });

        test("replace with null throws NullPointerException and changes nothing", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));

            expect(() => rows[2].replace(null)).toThrow(JavaException);

            expect(tasks()).toEqual([{id: 1, title: "a"}, {id: 2, title: "b"}]);
        });

        test("remove takes the item out of its list, and its row goes away", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));

            rows[1].remove();

            expect(tasks()).toEqual([{id: 2, title: "b"}]);
            expect(ul().innerHTML).toBe(`<!--$ id=0-->${row("2", "b")}<!--/-->`);
            expect(living()).toEqual(["b"]);
        });

        test("a change of the key makes a new row in the place of the old one, and the old row stops", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));
            const before = items();

            rows[1].patch({id: 3});

            expect(errors).toEqual([]);
            expect(tasks()).toEqual([{id: 3, title: "a"}, {id: 2, title: "b"}]);
            expect(items()[0]).not.toBe(before[0]);
            expect(items()[1]).toBe(before[1]);
            expect(bound).toEqual(["a", "b", "a"]);
            expect(living()).toEqual(["a", "b"]);
            expect(items().map((it) => it.textContent)).toEqual(["a", "b"]);
        });

        test("replace with an item of another key makes a new row too", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));

            rows[2].replace({id: 4, title: "d"});

            expect(errors).toEqual([]);
            expect(tasks()).toEqual([{id: 1, title: "a"}, {id: 4, title: "d"}]);
            expect(items().map((it) => it.textContent)).toEqual(["a", "d"]);
            expect(living()).toEqual(["a", "d"]);
        });

        test("a row that a click removes does not get the rest of that click", () => {
            const D_b = descriptor(2, "", template(`<li o:id="0"><button o:id="1"></button></li>`));
            const clicks: string[] = [];
            const U_b: UnitFunction = (u, task$) => {
                u.listen(u.el[0], "click", () => {
                    clicks.push("row");
                    task$.patch({title: "x"});
                }, true);
                u.listen(u.el[1], "click", () => task$.remove(), true);
            };
            const tasks = two();
            delegateEvents(["click"]);
            run(html(""), descriptor(0, "l"), (u) => u.list(0, D_b, U_b, () => tasks()!, (task: Task) => task.id));

            ul().querySelector("button")!.click();

            expect(clicks).toEqual([]);
            expect(tasks()).toEqual([{id: 2, title: "b"}]);
            expect(ul().querySelectorAll("li").length).toBe(1);
        });

        test("a row of a query changes the list state under the query", () => {
            const tasks = two();
            run(html(row("2", "b") + row("1", "a")), descriptor(0, "l"),
                (u) => u.list(0, D_i, U_a, () => query(tasks()!, [reversed]), (task: Task) => task.id));

            rows[1].remove();

            expect(errors).toEqual([]);
            expect(tasks()).toEqual([{id: 2, title: "b"}]);
            expect(ul().innerHTML).toBe(`<!--$ id=0-->${row("2", "b")}<!--/-->`);
        });

        test("a row that left its list changes nothing", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));
            const gone = rows[1];
            gone.remove();

            gone.patch({title: "x"});
            gone.replace({id: 1, title: "y"});
            gone.remove();

            expect(errors).toEqual([]);
            expect(tasks()).toEqual([{id: 2, title: "b"}]);
        });

        test("a place of a component of the item writes through the row, and the row keeps its nodes", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));
            const before = items();

            itemPlace(rows[1], "title")("x");

            expect(errors).toEqual([]);
            expect(tasks()).toEqual([{id: 1, title: "x"}, {id: 2, title: "b"}]);
            expect(items()).toEqual(before);
            expect(before[0].textContent).toBe("x");
        });

        test("a place of a row that left its list changes nothing", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));
            const title = itemPlace(rows[1], "title");
            rows[1].remove();

            title("x");

            expect(errors).toEqual([]);
            expect(tasks()).toEqual([{id: 2, title: "b"}]);
        });

        test("a row whose item the owner took out of the list changes nothing", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));
            const gone = rows[2];
            tasks([{id: 1, title: "a"}]);

            gone.patch({title: "x"});

            expect(tasks()).toEqual([{id: 1, title: "a"}]);
        });

        test("a row that left its list changes nothing, also when its item comes back to the same place", () => {
            const tasks = two();
            run(server, descriptor(0, "l"), list(tasks, false, U_a));
            const [first, second] = tasks()!;
            const gone = rows[1];
            tasks([second]);
            tasks([first, second]);

            gone.patch({title: "x"});

            expect(rows[1]).not.toBe(gone);
            expect(tasks()).toEqual([{id: 1, title: "a"}, {id: 2, title: "b"}]);
        });

        test("a row of a list that is not a list state reports it, and changes nothing", () => {
            const tasks = signal([{id: 1, title: "a"}, {id: 2, title: "b"}]);
            run(server, descriptor(0, "l"), list(tasks, false, U_a));

            rows[1].remove();

            expect(errors.map((error) => error.message)).toEqual(["A row of the list at <!--$ id=0--> cannot change its list"]);
            expect(tasks()).toEqual([{id: 1, title: "a"}, {id: 2, title: "b"}]);
            expect(items().length).toBe(2);
        });

        describe("of equal items", () => {
            const D_n = descriptor(1, "", template(`<li o:id="0"></li>`));
            let made: { item: Item, clicks: Signal<number> }[];
            const U_n: UnitFunction = (u, n$) => {
                const clicks = signal(0);
                made.push({item: n$ as unknown as Item, clicks});
                u.effect(() => text(u.el[0], `${n$.value()} c=${clicks()}`));
            };
            const texts = () => items().map((it) => it.textContent);
            const show = (nums: () => readonly number[]) =>
                run(html(""), descriptor(0, "l"), (u) => u.list(0, D_n, U_n, nums, (n: number) => n));

            beforeEach(() => {
                made = [];
            });

            test("remove takes out the item of its own row, and the other rows keep their state", () => {
                const nums = listState([7, 8, 7]);
                show(() => nums()!);
                made[2].clicks(1);

                made[2].item.remove();

                expect(errors).toEqual([]);
                expect(nums()).toEqual([7, 8]);
                expect(texts()).toEqual(["7 c=0", "8 c=0"]);
            });

            test("an equal item that stays keeps the state of its row, when the first of the two goes", () => {
                const nums = listState([7, 8, 7]);
                show(() => nums()!);
                made[2].clicks(1);

                made[0].item.remove();

                expect(nums()).toEqual([8, 7]);
                expect(texts()).toEqual(["8 c=0", "7 c=1"]);
            });

            test("replace changes the item of its own row", () => {
                const nums = listState([7, 8, 7]);
                show(() => nums()!);
                made[0].clicks(1);

                made[2].item.replace(9);

                expect(nums()).toEqual([7, 8, 9]);
                expect(texts()).toEqual(["7 c=1", "8 c=0", "9 c=0"]);
            });

            test("a row of a query changes the item at its own place in the list state", () => {
                const nums = listState([7, 8, 7]);
                show(() => query(nums()!, [reversed]));
                made[2].clicks(1);

                made[0].item.remove();

                expect(nums()).toEqual([7, 8]);
                expect(texts()).toEqual(["8 c=0", "7 c=1"]);
            });
        });

        describe("of a list in a field of an item", () => {
            type Group = { id: number, nums: number[] };
            const D_n = descriptor(1, "", template(`<li o:id="0"></li>`));
            const D_g = descriptor(0, "l", template(`<div><!--$ id=0--><!--/--></div>`));
            let made: { item: Item, clicks: Signal<number> }[];
            const U_n: UnitFunction = (u, n$) => {
                const clicks = signal(0);
                made.push({item: n$ as unknown as Item, clicks});
                u.effect(() => text(u.el[0], `${n$.value()} c=${clicks()}`));
            };
            const U_g: UnitFunction = (u, g$) =>
                u.list(0, D_n, U_n, () => field(g$ as unknown as Item, "nums")!, (n: number) => n);
            const texts = () => items().map((it) => it.textContent);
            const show = (groups: ListState<Group>) =>
                run(html(""), descriptor(0, "l"), (u) => u.list(0, D_g, U_g, () => groups()!, (g: Group) => g.id));

            beforeEach(() => {
                made = [];
            });

            test("remove takes the item out of the list of its item, and the other rows keep their state", () => {
                const groups = listState<Group>([{id: 1, nums: [7, 8, 7]}, {id: 2, nums: [5]}]);
                show(groups);
                made[2].clicks(1);

                made[0].item.remove();

                expect(errors).toEqual([]);
                expect(groups()).toEqual([{id: 1, nums: [8, 7]}, {id: 2, nums: [5]}]);
                expect(texts()).toEqual(["8 c=0", "7 c=1", "5 c=0"]);
            });

            test("replace changes the item in the list of its own item only", () => {
                const groups = listState<Group>([{id: 1, nums: [7]}, {id: 2, nums: [7]}]);
                show(groups);

                made[1].item.replace(9);

                expect(errors).toEqual([]);
                expect(groups()).toEqual([{id: 1, nums: [7]}, {id: 2, nums: [9]}]);
                expect(texts()).toEqual(["7 c=0", "9 c=0"]);
            });
        });
    });

    test("keeps the parent bound when its function asks for a list that its descriptor does not have", () => {
        run(`<!--$k3f9a id=0--><!--$ id=0--><!--/--><!--/-->`, descriptor(0, "s"), list(signal([])));

        expect(errors.map((it) => it.message)).toEqual([expect.stringContaining("has no list with the id 0")]);
    });
});
