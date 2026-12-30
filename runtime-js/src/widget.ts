import {computed} from "alien-signals";
import type {Page} from "./page.ts";
import {effect, type Scope, untracked} from "./scope.ts";

export interface Widget {
    update?(...args: unknown[]): void;

    destroy(): void;
}

export type WidgetFunction = (element: Element, ...args: any[]) => Widget;

export class WidgetRef {
    widget: Widget | null = null;

    get(): Widget | null {
        return this.widget;
    }
}

const TURNS = 100;

export function bindWidget(scope: Scope, page: Page, element: Element, fn: WidgetFunction,
                           args: () => readonly unknown[], ref: WidgetRef): void {
    const name = fn.name || "(anonymous)";
    const inputs = computed(args);
    let applied: readonly unknown[] | undefined;
    let stopped = false;

    const attempt = (run: () => void) => {
        try {
            untracked(run);
        } catch (error) {
            page.failWidget(name, error);
        }
    };

    const destroy = () => {
        const widget = ref.widget;
        ref.widget = null;
        if (widget !== null) attempt(() => widget.destroy());
    };

    const create = (values: readonly unknown[]) => {
        const widget = fn(element, ...values);
        if (typeof widget?.destroy !== "function") {
            throw new TypeError("The widget function did not return an object with the function destroy");
        }

        ref.widget = widget;
        if (stopped) destroy();
    };

    const apply = (values: readonly unknown[]) => {
        const widget = ref.widget;
        if (widget?.update) {
            attempt(() => widget.update!(...values));
        } else {
            destroy();
            attempt(() => create(values));
        }
    };

    scope.add(() => {
        stopped = true;
        destroy();
    });
    scope.add(effect(() => {
        for (let turn = 0; !stopped; turn++) {
            const values = inputs();
            if (values === applied) return;

            if (turn === TURNS) {
                page.failWidget(name, new Error(`The widget changed its own arguments ${TURNS} times in one update`));
                return;
            }
            applied = values;
            apply(values);
        }
    }));
}
