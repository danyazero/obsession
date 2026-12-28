// @vitest-environment happy-dom
import { expect, test } from "vitest";
import { during, isChoice, isChoosing } from "../src/choice.ts";

function event(html: string, type: string): Event {
    const parent = document.createElement("div");
    parent.innerHTML = html;
    const event = new Event(type);
    parent.firstElementChild!.dispatchEvent(event);

    return event;
}

test.each([
    ["<button></button>", "click"],
    ["<form></form>", "submit"],
    [`<input type="text">`, "change"],
    [`<input type="range">`, "change"],
    [`<input type="checkbox">`, "input"],
    [`<input type="radio">`, "input"],
    ["<select></select>", "input"],
    ["<select multiple></select>", "input"],
])("%s with the event %s is a choice", (html, type) => {
    expect(isChoice(event(html, type))).toBe(true);
});

test.each([
    [`<input type="text">`, "input"],
    [`<input type="range">`, "input"],
    ["<textarea></textarea>", "input"],
    ["<div contenteditable></div>", "input"],
    [`<input type="text">`, "keydown"],
    ["<div></div>", "pointermove"],
])("%s with the event %s is not a choice", (html, type) => {
    expect(isChoice(event(html, type))).toBe(false);
});

test("a choice ends with its handler, also when the handler fails", () => {
    expect(() => during(true, () => {
        expect(isChoosing()).toBe(true);
        during(false, () => expect(isChoosing()).toBe(false));
        expect(isChoosing()).toBe(true);
        throw new Error("no");
    })).toThrow("no");

    expect(isChoosing()).toBe(false);
});
