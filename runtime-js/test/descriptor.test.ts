// @vitest-environment happy-dom
import { describe, expect, test } from "vitest";
import { check, type Descriptor, descriptor } from "../src/descriptor.ts";
import { index } from "../src/index.ts";

function problems(inner: string, d: Descriptor) {
    document.body.innerHTML = `<!--$k3f9a id=0-->${inner}<!--/-->`;

    return check(index(document.body).top.children.get(0)!, d);
}

describe("address check", () => {
    test("accepts a unit whose markup agrees with its descriptor", () => {
        const markup = `<a o:id="0"></a>`
            + `<!--$h77c1 id=0--><!--/-->`
            + `<!--$ id=1--><!--/-->`
            + `<!--$ id=2--><!--/-->`
            + `<!--$ id=3-->n=1<!--/-->`
            + `<!--&k3f9a id=4--><!--/-->`
            + `<!--$ id=5--><!--/-->`;

        expect(problems(markup, descriptor(1, "clstot"))).toEqual([]);
    });

    test("accepts a unit without the boundary of a slot content, because a wrapper that the browser creates makes it", () => {
        expect(problems(`<!--$h77c1 id=0--><!--/-->`, descriptor(0, "co"))).toEqual([]);
    });

    test.each([
        ["element that is not there", `<a o:id="0"></a>`, descriptor(2, ""), "There is no element with the o:id 1"],
        ["element that the descriptor does not have", `<a o:id="0"></a>`, descriptor(0, ""), "The element with the o:id 0 is not in the descriptor"],
        ["element with a very large o:id", `<a o:id="4294967294"></a>`, descriptor(0, ""), "The element with the o:id 4294967294 is not in the descriptor"],
        ["two elements with one o:id", `<a o:id="0"></a><b o:id="0"></b>`, descriptor(1, ""), "the same o:id 0"],
        ["child boundary that is not there", ``, descriptor(0, "c"), "There is no child boundary with the id 0"],
        ["child boundary that the descriptor does not have", `<!--$ id=0--><!--/-->`, descriptor(0, ""), "The child boundary with the id 0 is not in the descriptor"],
        ["child boundary of another kind", `<!--$ id=0--><!--/-->`, descriptor(0, "c"), "is not a component"],
        ["slot content that is not a slot", `<!--$h77c1 id=0--><!--/-->`, descriptor(0, "o"), "is not a slot content"],
        ["text boundary with an element", `<!--$ id=0--><b></b><!--/-->`, descriptor(0, "t"), "holds more than one text node"],
        ["text boundary with two text nodes", `<!--$ id=0-->a<!---->b<!--/-->`, descriptor(0, "t"), "holds more than one text node"],
    ])("finds a %s", (_, inner, d, problem) => {
        expect(problems(inner, d).join("\n")).toContain(problem);
    });
});

describe("check of the descriptor", () => {
    test.each([
        ["kind that the runtime does not know", descriptor(0, "x"), "The descriptor has the children 'x'"],
        ["negative number of elements", descriptor(-1, ""), "The descriptor has the number of elements -1"],
        ["number of elements that is not an integer", descriptor(1.5, ""), "The descriptor has the number of elements 1.5"],
        ["template that is not a function", descriptor(0, "", 5 as never), "The template of the descriptor is not a function"],
        ["init that is not a function", descriptor(0, "", undefined, 5 as never), "The init of the descriptor is not a function"],
    ])("finds a %s", (_, d, problem) => {
        expect(problems(``, d).join("\n")).toContain(problem);
    });

    test("does not compare the addresses when the descriptor is not valid", () => {
        expect(problems(`<a o:id="0"></a>`, descriptor(-1, "x"))).toHaveLength(2);
    });
});
