// @vitest-environment happy-dom
import { describe, expect, test } from "vitest";
import { type BoundaryRecord, index, owner } from "../src";

function page(html: string) {
    document.body.innerHTML = html;

    return index(document.body);
}

function child(boundary: BoundaryRecord, ...ids: number[]): BoundaryRecord {
    return ids.reduce((current, id) => {
        const next = current.children.get(id);
        if (next === undefined) throw new Error(`No child boundary ${id}`);
        return next;
    }, boundary);
}

describe("index of the page", () => {
    test("holds the records of the full example of the runtime spec", () => {
        const { top, problems } = page(`
      <!--$k3f9a id=0 ref=1-->
      <div>
        <!--$h77c1 id=0 ref=2-->
        <div>
          <button o:id="0">toggle</button>
          <!--&k3f9a id=1-->
          <button o:id="0">n=0</button>
          <!--/-->
        </div>
        <!--/-->
        <ul>
          <!--$ id=2-->
            <!--$ k=Milk--><li o:id="0">Milk</li><!--/-->
            <!--$ k=Bread--><li o:id="0">Bread</li><!--/-->
          <!--/-->
        </ul>
      </div>
      <!--/-->`);

        const home = child(top, 0);
        const panel = child(home, 0);
        const slot = child(home, 1);
        const list = child(home, 2);

        expect(problems).toEqual([]);
        expect([home.hash, home.ref, home.effective]).toEqual(["k3f9a", 1, "k3f9a"]);
        expect([panel.hash, panel.ref]).toEqual(["h77c1", 2]);
        expect(panel.el.map((e) => e.textContent)).toEqual(["toggle"]);
        expect(panel.children.size).toBe(0);
        expect([slot.sigil, slot.parent]).toEqual(["&", home]);
        expect(slot.el.map((e) => e.textContent)).toEqual(["n=0"]);
        expect(list.effective).toBe("k3f9a");
        expect(list.items.map((item) => item.key)).toEqual(["Milk", "Bread"]);
        expect(list.items.map((item) => item.el[0].textContent)).toEqual(["Milk", "Bread"]);
        expect([home, panel, slot, list, ...list.items].every((boundary) => boundary.close !== null)).toBe(true);
    });

    test("gives a nested slot to the slot in whose code it is written", () => {
        const { top, problems } = page(`
      <!--$k3f9a id=0-->
        <!--$h77c1 id=0-->
          <!--&k3f9a id=1-->
            <!--$h77c1 id=0-->
              <!--&k3f9a id=1--><b o:id="0">B</b><!--/-->
            <!--/-->
          <!--/-->
        <!--/-->
      <!--/-->`);

        const home = child(top, 0);
        const slotA = child(home, 1);

        expect(problems).toEqual([]);
        expect([...home.children.keys()]).toEqual([0, 1]);
        expect([...slotA.children.keys()]).toEqual([0, 1]);
        expect(child(slotA, 1).el[0].textContent).toBe("B");
        expect(child(slotA, 0).children.size).toBe(0);
    });

    test("gives a slot in a row to the row", () => {
        const { top } = page(`
      <!--$k3f9a id=0-->
        <!--$ id=0-->
          <!--$ k=a-->
            <!--$h77c1 id=0--><!--&k3f9a id=1-->x<!--/--><!--/-->
          <!--/-->
        <!--/-->
      <!--/-->`);

        const row = child(top, 0, 0).items[0];

        expect([...row.children.keys()]).toEqual([0, 1]);
        expect(child(row, 1).parent).toBe(row);
    });

    test("gives a slot to the row of the caller when the row is a component, and keeps the slots of the component", () => {
        const { top } = page(`
      <!--$k3f9a id=0-->
        <!--$ id=0-->
          <!--$h77c1 k=a ref=1--><p o:id="0"><!--&k3f9a id=1-->a<!--/--></p><!--$h77c1 id=1--><!--/--><!--/-->
          <!--$h77c1 k=b ref=2--><p o:id="0"><!--&k3f9a id=1-->b<!--/--></p><!--$h77c1 id=1--><!--/--><!--/-->
        <!--/-->
      <!--/-->`);

        const [a, b] = child(top, 0, 0).items;

        expect(child(top, 0, 0).children.size).toBe(0);
        expect([...a.children.keys()]).toEqual([1]);
        expect([...a.row!.children.keys()]).toEqual([1]);
        expect(child(a.row!, 1).open!.nextSibling!.textContent).toBe("a");
        expect(child(b.row!, 1).open!.nextSibling!.textContent).toBe("b");
        expect(a.row!.effective).toBe("k3f9a");
        expect(a.row!.close).toBe(a.close);
        expect(a.el[0].localName).toBe("p");
    });

    test("keeps a dynamic text as an ordinary boundary", () => {
        const { top } = page(`<!--$k3f9a id=0--><p o:id="0">a<!--$ id=0-->n=1<!--/--></p><!--/-->`);

        const text = child(top, 0, 0);

        expect([text.hash, text.effective]).toEqual(["", "k3f9a"]);
        expect(text.open!.nextSibling!.textContent).toBe("n=1");
        expect(text.el).toEqual([]);
    });

    test("ignores other comments and unknown fields", () => {
        const { top, problems } = page(`<!-- note --><!--$k3f9a  id=0 later=x ref=3--><!--/-->`);

        expect(problems).toEqual([]);
        expect([child(top, 0).hash, child(top, 0).ref]).toEqual(["k3f9a", 3]);
    });

    test("gives the empty pair of a slot in a template to its unit, by the number of the slot", () => {
        const template = document.createElement("template");
        template.innerHTML = `<div o:id="0"><!--& s=0--><!--/--><p><!--& s=1--><!--/--></p></div>`;
        const unit = owner();

        const { problems } = index(template.content.firstChild!, unit);

        expect(problems).toEqual([]);
        expect([...unit.slots.keys()]).toEqual([0, 1]);
        expect(unit.slots.get(1)!.open!.parentNode!.nodeName).toBe("P");
        expect([...unit.children.keys()]).toEqual([]);
    });

    test("indexes a fragment into the record of its unit", () => {
        const template = document.createElement("template");
        template.innerHTML = `<li o:id="0"><!--$ id=0--><!--/--><span o:id="1"></span></li>`;
        const unit = owner();

        const { problems } = index(template.content.firstChild!, unit);

        expect(problems).toEqual([]);
        expect(unit.el.map((e) => e.localName)).toEqual(["li", "span"]);
        expect([...unit.children.keys()]).toEqual([0]);
    });
});

describe("problems of the markup", () => {
    test.each([
        ["boundary without a close", `<!--$k3f9a id=0--><p></p>`, (top: BoundaryRecord) => child(top, 0), "has no close"],
        ["extra close", `<!--$k3f9a id=0--><!--/--><!--/-->`, (top: BoundaryRecord) => top, "extra close"],
        ["slot without its owner", `<!--$k3f9a id=0--><!--&h77c1 id=1--><!--/--><!--/-->`, null, "has the hash 'h77c1'"],
        ["two elements with one o:id", `<!--$k3f9a id=0--><a o:id="0"></a><b o:id="0"></b><!--/-->`, (top: BoundaryRecord) => child(top, 0), "the same o:id"],
        ["o:id that is not a number", `<!--$k3f9a id=0--><a o:id="x"></a><!--/-->`, (top: BoundaryRecord) => child(top, 0), "not a number"],
        ["two boundaries with one id", `<!--$k3f9a id=0--><!--$ id=0--><!--/--><!--$ id=0--><!--/--><!--/-->`, (top: BoundaryRecord) => child(top, 0), "the same boundary id"],
        ["id that is not a number", `<!--$k3f9a id=x--><!--/-->`, null, "not a number"],
        ["id that is not a safe integer", `<!--$k3f9a id=9007199254740992--><!--/-->`, null, "not a number"],
        ["boundary without an id and a key", `<!--$k3f9a ref=1--><!--/-->`, null, "no id and no key"],
        ["two slots with one number", `<!--$k3f9a id=0--><!--& s=0--><!--/--><!--& s=0--><!--/--><!--/-->`, (top: BoundaryRecord) => child(top, 0), "the same id 0"],
    ])("%s", (_, html, holder, message) => {
        const { top, problems } = page(html);

        expect(problems.join("\n")).toContain(message);
        if (holder !== null) {
            expect(holder(top).errors.join("\n")).toContain(message);
        }
    });
});