import type { Page } from "./page.ts";

export interface FailureRecord {
    readonly id: string;
    readonly types: readonly string[];
    readonly details?: unknown;
}

export function showFailure(root: ParentNode, record: Element, page: Page): void {
    const failure = read(record, page);
    const template = record.ownerDocument.getElementById("o:failure-page");
    if (!(template instanceof HTMLTemplateElement)) {
        page.report("The page shows no error page", ["There is no template with the id o:failure-page"]);
        return;
    }

    root.replaceChildren(template.content);
    if (failure !== null) {
        page.report("The render of the page failed on the server", [
            `The incident id is ${failure.id}`,
            `The types of the exception are ${failure.types.join(", ")}`,
        ]);
    }
}

function read(record: Element, page: Page): FailureRecord | null {
    try {
        const failure = JSON.parse(record.textContent ?? "");
        if (typeof failure !== "object" || failure === null || typeof failure.id !== "string"
            || !Array.isArray(failure.types) || !failure.types.every((type: unknown) => typeof type === "string")) {
            throw new Error("The failure record is not an object with an id and a list of types");
        }
        return failure;
    } catch (e) {
        page.report("The render of the page failed on the server, and the failure record is not valid", [String(e)]);
        return null;
    }
}
