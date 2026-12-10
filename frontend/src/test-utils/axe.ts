import axe from "axe-core";
import { expect } from "vitest";

const WCAG_TAGS = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

// jsdom has no layout and no computed colours, so the colour-contrast rule cannot run here.
// Contrast is checked by themeTokens.test.ts (token values) and by Lighthouse (real pages).
export async function expectNoAxeViolations(
  context: Element = document.body,
): Promise<void> {
  const results = await axe.run(context, {
    runOnly: { type: "tag", values: WCAG_TAGS },
    rules: { "color-contrast": { enabled: false } },
    resultTypes: ["violations"],
  });
  const problems = describeViolations(results.violations);
  // The message lists every violation in full; the default diff shortens long values.
  expect(problems, problems.join("\n")).toEqual([]);
}

function describeViolations(violations: readonly axe.Result[]): string[] {
  return violations.map((violation) => {
    const targets = violation.nodes.map((node) => String(node.target));
    return `${violation.id}: ${violation.help} [${targets.join(" | ")}]`;
  });
}
