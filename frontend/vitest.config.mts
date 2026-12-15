import react from "@vitejs/plugin-react";
import tsconfigPaths from "vite-tsconfig-paths";
import { defineConfig } from "vitest/config";

// One axe run on a large view in jsdom can take several seconds.
const TEST_TIMEOUT_MS = 20_000;

export default defineConfig({
  plugins: [tsconfigPaths(), react()],
  test: {
    environment: "jsdom",
    setupFiles: ["./vitest.setup.ts"],
    include: ["src/**/*.test.{ts,tsx}"],
    testTimeout: TEST_TIMEOUT_MS,
    coverage: {
      provider: "v8",
      include: ["src/**/*.{ts,tsx}"],
      exclude: ["src/**/*.test.{ts,tsx}", "src/test-utils/**", "src/**/*.d.ts"],
      reporter: ["text-summary", "lcov", "html"],
      reportsDirectory: "./coverage",
    },
  },
});
