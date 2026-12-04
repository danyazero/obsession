import type { BoundaryRecord } from "../index.ts";
import type { Descriptor } from "../descriptor.ts";
import type { Content, UnitFunction } from "../bind.ts";
import type { Page } from "../page.ts";
import { data, textBetween } from "../dom.ts";
import { effect } from "../scope.ts";
import { where } from "../descriptor.ts";

type BindChild = (record: BoundaryRecord, descriptor: Descriptor, fn: UnitFunction) => void;

export function bindSlot(page: Page, place: BoundaryRecord | undefined, content: Content, bind: BindChild): void {
    const boundary = place ?? content.from.children.get(content.id);
    if (boundary === undefined || boundary.close === null) {
        page.report(`The slot content with the id ${content.id} at ${where(content.from)} has no place`, [
            "The wrapper has no empty pair for it, and the server did not write it",
        ]);
        return;
    }

    if ("value" in content) {
        const node = textBetween(boundary.open!, boundary.close);
        effect(() => data(node, content.value()));
        return;
    }

    const record = place === undefined ? boundary : page.boundaries.insert(place, content.descriptor);
    if (record !== null) bind(record, content.descriptor, content.fn);
}
