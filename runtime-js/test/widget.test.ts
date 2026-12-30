// @vitest-environment happy-dom
import {endBatch, signal, startBatch} from "alien-signals";
import {afterEach, beforeEach, describe, expect, test, vi} from "vitest";
import type {PageError, UnitFunction} from "../src/bind.ts";
import {descriptor, type Descriptor} from "../src/descriptor.ts";
import {fragment, text} from "../src/dom.ts";
import {start} from "../src/start.ts";
import type {WidgetRef} from "../src/widget.ts";

const CHART = `<!--$k3f9a id=0--><div o:id="0">chart</div><!--/-->`;

let log: string[];
let errors: PageError[];
let stop: (() => void) | undefined;

beforeEach(() => {
    log = [];
    errors = [];
    vi.spyOn(console, "error").mockImplementation(() => {
    });
});

afterEach(() => {
    stop?.();
    stop = undefined;
    vi.restoreAllMocks();
});

function run(fn: UnitFunction, html = CHART, d: Descriptor = descriptor(1, "")) {
    document.body.innerHTML = html;
    stop = start(d, fn, {onError: (error) => errors.push(error)});

    return stop;
}

function line(_element: Element, ...args: unknown[]) {
    log.push(`line ${args}`);

    return {
        update: (...args: unknown[]) => {
            log.push(`update ${args}`);
        },
        destroy: () => {
            log.push(`destroy ${args}`);
        },
    };
}

function gauge(_element: Element, ...args: unknown[]) {
    log.push(`gauge ${args}`);

    return {
        destroy: () => {
            log.push(`destroy ${args}`);
        },
    };
}

describe("life cycle of a widget", () => {
    test("gives the element and the arguments to the function, all arguments to update, and destroys at the stop", () => {
        const points = signal(1);
        const elements: Element[] = [];
        const chart = (element: Element, ...args: unknown[]) => {
            elements.push(element);

            return line(element, ...args);
        };
        const stop = run((u) => u.mount(u.el[0], chart, () => [points(), "red"]));

        points(2);
        stop();
        points(3);

        expect(elements).toEqual([document.querySelector("div")]);
        expect(log).toEqual(["line 1,red", "update 2,red", "destroy 1,red"]);
    });

    test("makes the widget again when the object has no update", () => {
        const points = signal(1);
        const stop = run((u) => u.mount(u.el[0], gauge, () => [points()]));

        points(2);
        stop();

        expect(log).toEqual(["gauge 1", "destroy 1", "gauge 2", "destroy 2"]);
    });

    test("calls update one time for the changes of one batch", () => {
        const points = signal(1);
        const color = signal("red");
        run((u) => u.mount(u.el[0], line, () => [points(), color()]));

        startBatch();
        points(2);
        color("blue");
        endBatch();

        expect(log).toEqual(["line 1,red", "update 2,blue"]);
    });

    test("calls update and destroy as methods of the object", () => {
        const points = signal(1);
        class Chart {
            private readonly name = "chart";

            update(value: number) {
                log.push(`${this.name} ${value}`);
            }

            destroy() {
                log.push(`${this.name} destroy`);
            }
        }
        const stop = run((u) => u.mount(u.el[0], () => new Chart(), () => [points()]));

        points(2);
        stop();

        expect(log).toEqual(["chart 2", "chart destroy"]);
    });

    test("destroys the widget of a branch that closes, and makes a new one when it opens", () => {
        const open = signal(true);
        const branch = descriptor(1, "", fragment(`<div o:id="0"></div>`));
        run((u) => u.show(0, () => open(), branch, (b) => b.mount(b.el[0], line, () => ["a"]), null, null),
            `<!--$k3f9a id=0--><!--$ id=0--><div o:id="0"></div><!--/--><!--/-->`, descriptor(0, "s"));

        open(false);
        open(true);

        expect(log).toEqual(["line a", "destroy a", "line a"]);
    });

    test("destroys the widget of a row that is removed, and keeps the widget of a row that moves", () => {
        const rows = signal(["a", "b", "c"]);
        const row = descriptor(1, "", fragment(`<li o:id="0"></li>`));
        const bindRow: UnitFunction = (u, p) => u.mount(u.el[0], line, () => [p.value()]);
        run((u) => u.list(0, row, bindRow, () => rows(), (item) => item),
            `<!--$k3f9a id=0--><!--$ id=0-->`
            + ["a", "b", "c"].map(key => `<!--$ k=${key}--><li o:id="0"></li><!--/-->`).join("") + `<!--/--><!--/-->`,
            descriptor(0, "l"));

        rows(["c", "a"]);

        expect(log).toEqual(["line a", "line b", "line c", "destroy b"]);
    });
});

describe("inputs of a widget", () => {
    test("are only the values that the arguments read", () => {
        const points = signal(1);
        const other = signal(1);
        const greedy = (...args: [Element, number, () => number]) => {
            other();
            args[2]();

            return {
                update: () => {
                    log.push(`update ${other()}`);
                },
                destroy: () => {
                    other();
                },
            };
        };
        run((u) => u.mount(u.el[0], greedy, () => [points(), () => other()]));

        other(2);
        points(2);
        other(3);

        expect(log).toEqual(["update 2"]);
    });

    test("are not inputs of the condition whose branch closes, when destroy reads them", () => {
        const open = signal(true);
        const other = signal(1);
        const reading = () => ({
            destroy: () => {
                other();
            },
        });
        const condition = () => {
            log.push("condition");

            return open();
        };
        run((u) => u.show(0, condition, descriptor(1, ""), (b) => b.mount(b.el[0], reading, () => []), null, null),
            `<!--$k3f9a id=0--><!--$ id=0--><div o:id="0"></div><!--/--><!--/-->`, descriptor(0, "s"));

        open(false);
        other(2);

        expect(log).toEqual(["condition", "condition"]);
    });

    test("give an update when a callback that the widget function calls immediately changes them", () => {
        const points = signal(1);
        const eager = (element: Element, value: number, select: (value: number) => void) => {
            const widget = line(element, value);
            select(5);

            return widget;
        };
        run((u) => u.mount(u.el[0], eager, () => [points(), (value: number) => points(value)]));

        expect(log.map((entry) => entry.split(",")[0])).toEqual(["line 1", "update 5"]);
    });

    test("give a new update when a callback that update calls immediately changes them", () => {
        const points = signal(1);
        const clamp = (_element: Element, _value: number, change: (value: number) => void) => ({
            update: (value: number) => {
                log.push(`update ${value}`);
                change(Math.min(value, 10));
            },
            destroy: () => {
            },
        });
        run((u) => u.mount(u.el[0], clamp, () => [points(), (value: number) => points(value)]));

        points(50);
        points(3);

        expect(log).toEqual(["update 50", "update 10", "update 3"]);
        expect(errors).toEqual([]);
    });

    test("that the widget changes without an end are reported, and the page continues", () => {
        const points = signal(0);
        const endless = (_element: Element, value: number, change: (value: number) => void) => {
            change(value + 1);

            return {
                update: (value: number) => change(value + 1),
                destroy: () => {
                },
            };
        };
        run((u) => {
            u.mount(u.el[0], endless, () => [points(), (value: number) => points(value)]);
            u.effect(() => {
                log.push(`effect ${points()}`);
            });
        });

        expect(errors).toEqual([{
            kind: "widget",
            widget: "endless",
            error: new Error("The widget changed its own arguments 100 times in one update"),
        }]);
        expect(log).toEqual(["effect 100"]);
    });

    test("change the other bindings of the page when a callback runs immediately", () => {
        const selected = signal("none");
        const eager = (element: Element, select: (value: string) => void) => {
            select("first");

            return line(element);
        };
        run((u) => {
            u.effect(() => text(u.el[1], selected()));
            u.mount(u.el[0], eager, () => [(value: string) => selected(value)]);
        }, `<!--$k3f9a id=0--><div o:id="0"></div><p o:id="1">none</p><!--/-->`, descriptor(2, ""));

        expect(document.querySelector("p")!.textContent).toBe("first");
    });
});

describe("a widget that stops its own unit", () => {
    const branch = descriptor(1, "", fragment(`<div o:id="0"></div>`));

    function show(mount: (open: (value: boolean) => void) => UnitFunction, open = signal(false)) {
        run((u) => u.show(0, () => open(), branch, mount((value) => open(value)), null, null),
            `<!--$k3f9a id=0--><!--$ id=0--><!--/--><!--/-->`, descriptor(0, "s"));

        return open;
    }

    test("in update is destroyed one time", () => {
        const points = signal(1);
        const closing = (_element: Element, _value: number, close: () => void) => ({
            update: () => {
                log.push("update");
                close();
            },
            destroy: () => {
                log.push("destroy");
            },
        });
        const open = show((set) => (u) => u.mount(u.el[0], closing, () => [points(), () => set(false)]));

        open(true);
        points(2);
        points(3);

        expect(log).toEqual(["update", "destroy"]);
        expect(document.querySelector("div")).toBeNull();
    });

    test("in the widget function that runs again is destroyed when the function returns", () => {
        const points = signal(1);
        const closing = (element: Element, value: number, close: () => void) => {
            if (value === 2) close();

            return gauge(element, value);
        };
        const open = show((set) => (u) => u.mount(u.el[0], closing, () => [points(), () => set(false)]));

        open(true);
        points(2);
        points(3);

        expect(log).toEqual(["gauge 1", "destroy 1", "gauge 2", "destroy 2"]);
    });
});

describe("a failure of a widget", () => {
    const broken = new Error("broken");

    test("in the widget function goes to onError with its name, and the next change calls the function again", () => {
        const points = signal(1);
        const pie = (element: Element, value: number) => {
            if (value === 1) throw broken;

            return line(element, value);
        };
        run((u) => {
            u.mount(u.el[0], pie, () => [points()]);
            u.effect(() => {
                log.push(`effect ${points()}`);
            });
        });

        points(2);

        expect(errors).toEqual([{kind: "widget", widget: "pie", error: broken}]);
        expect(log).toEqual(["effect 1", "line 2", "effect 2"]);
    });

    test("in update keeps the widget, and the next change calls update again", () => {
        const points = signal(1);
        const pie = () => ({
            update: (value: number) => {
                if (value === 2) throw broken;
                log.push(`update ${value}`);
            },
            destroy: () => {
                log.push("destroy");
            },
        });
        const stop = run((u) => u.mount(u.el[0], pie, () => [points()]));

        points(2);
        points(3);
        stop();

        expect(errors).toEqual([{kind: "widget", widget: "pie", error: broken}]);
        expect(log).toEqual(["update 3", "destroy"]);
    });

    test("in destroy does not stop the new widget or the cleanup of the page", () => {
        const points = signal(1);
        const pie = (_element: Element, value: number) => {
            log.push(`pie ${value}`);

            return {
                destroy: () => {
                    throw broken;
                },
            };
        };
        const stop = run((u) => u.mount(u.el[0], pie, () => [points()]));

        points(2);
        stop();

        expect(errors).toEqual([
            {kind: "widget", widget: "pie", error: broken},
            {kind: "widget", widget: "pie", error: broken},
        ]);
        expect(log).toEqual(["pie 1", "pie 2"]);
    });

    test.each([
        ["nothing", undefined],
        ["null", null],
        ["an object without destroy", {update: () => {}}],
    ])("is a function that returns %s", (_name, widget) => {
        const pie = () => widget as never;
        run((u) => u.mount(u.el[0], pie, () => []));

        expect(errors).toEqual([{
            kind: "widget",
            widget: "pie",
            error: new TypeError("The widget function did not return an object with the function destroy"),
        }]);
    });
});

describe("reference to a widget", () => {
    test("gives the widget while it exists, and the new one after a change", () => {
        const points = signal(1);
        const made: unknown[] = [];
        let ref!: WidgetRef;
        let before: unknown;
        const pie = (element: Element, value: number) => {
            const widget = gauge(element, value);
            made.push(widget);

            return widget;
        };
        const stop = run((u) => {
            ref = u.widget();
            before = ref.get();
            u.mount(u.el[0], pie, () => [points()], ref);
        });

        const first = ref.get();
        points(2);
        const second = ref.get();
        stop();

        expect(before).toBeNull();
        expect(made).toHaveLength(2);
        expect(first).toBe(made[0]);
        expect(second).toBe(made[1]);
        expect(ref.get()).toBeNull();
    });

    test("does not run the code that read it when the widget changes", () => {
        const points = signal(1);
        run((u) => {
            const ref = u.widget();
            u.mount(u.el[0], gauge, () => [points()], ref);
            u.effect(() => {
                log.push(`read ${ref.get() !== null}`);
            });
        });

        points(2);

        expect(log).toEqual(["gauge 1", "read true", "destroy 1", "gauge 2"]);
    });
});
