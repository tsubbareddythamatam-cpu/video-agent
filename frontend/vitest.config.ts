import path from "node:path";
import { fileURLToPath } from "node:url";
import { defineConfig } from "vitest/config";

const root = path.dirname(fileURLToPath(import.meta.url));

export default defineConfig({
  // tsconfig uses jsx: "preserve" (for Next.js); tests need the automatic
  // runtime so .tsx files run without importing React everywhere.
  esbuild: { jsx: "automatic" },
  resolve: {
    alias: { "@": root }
  },
  test: {
    environment: "jsdom",
    environmentOptions: {
      jsdom: { url: "http://localhost/" }
    },
    setupFiles: ["./tests/setup.ts"],
    include: ["tests/**/*.test.{ts,tsx}"],
    coverage: {
      provider: "v8",
      reporter: ["text", "html"],
      // The 100% gate applies to the shared building blocks. Pages are
      // covered by behaviour tests for their main states (see TESTING.md),
      // and store/settings.ts has an env-dependent default branch, so they
      // are intentionally outside the threshold gate.
      include: ["lib/**", "components/**"],
      thresholds: {
        lines: 100,
        branches: 100,
        functions: 100,
        statements: 100
      }
    }
  }
});
