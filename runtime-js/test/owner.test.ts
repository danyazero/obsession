import { describe, expect, test } from "vitest";
import { signal } from "alien-signals";
import { effect, own } from "../src/scope.ts";

describe("own", () => {
    test("stops the effects of the scope at the dispose", () => {
        const count = signal(0);
        let runs = 0;
        const dispose = own(() => {
            effect(() => {
                count();
                runs++;
            });
        });

        count(1);
        dispose();
        count(2);

        expect(runs).toBe(2);
    });
    test("disposes the children together with their owner", () => {
        const count = signal(0);
        let runs = 0;
        const dispose = own(() => {
            own(() => {
                own(() => {
                    effect(() => {
                        count();
                        runs++;
                    });
                });
            });
        });

        dispose();
        count(1);

        expect(runs).toBe(1);
    });

    test("keeps a child when the effect that created it runs again", () => {
        const source = signal(0);
        const tick = signal(0);
        let runs = 0;
        const dispose = own(() => {
            effect(() => {
                source();
                own(() => {
                    effect(() => {
                        tick();
                        runs++;
                    });
                });
            });
        });

        source(1);
        tick(1);
        dispose();
        tick(2);

        expect(runs).toBe(4);
    });

    test("stops the effects that were created before an error and gives the error back", () => {
        const count = signal(0);
        let runs = 0;

        expect(() => own(() => {
            effect(() => {
                count();
                runs++;
            });
            throw new Error("broken");
        })).toThrow("broken");
        count(1);

        expect(runs).toBe(1);
    });
});
