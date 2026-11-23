import { fileURLToPath } from "node:url";
import { defineConfig } from "vitest/config";

export default defineConfig({
    resolve: {
        alias: {
            rxcore: fileURLToPath(new URL("./src/rxcore.ts", import.meta.url)),
        },
    },
});
