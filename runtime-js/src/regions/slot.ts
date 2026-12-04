import type { BoundaryRecord } from "../index.ts";
import type { Binder, Content } from "../bind.ts";
import { data, textBetween } from "../dom.ts";
import { effect } from "../scope.ts";
import { where } from "../descriptor.ts";

export function bindSlot(binder: Binder, place: BoundaryRecord | undefined, content: Content): void {
    const boundary = place ?? content.from.children.get(content.id);
    if (boundary === undefined || boundary.close === null) {
        binder.page.report(`The slot content with the id ${content.id} at ${where(content.from)} has no place`, [
            "The wrapper has no empty pair for it, and the server did not write it",
        ]);
        return;
    }

    if ("value" in content) {
        const node = textBetween(boundary.open!, boundary.close);
        effect(() => data(node, content.value()));
        return;
    }

    const record = place === undefined ? boundary : binder.page.boundaries.insert(place, content.descriptor);
    if (record !== null) binder.bind(record, content.descriptor, content.fn, null, undefined);
}
