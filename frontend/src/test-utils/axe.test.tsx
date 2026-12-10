import { render } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { expectNoAxeViolations } from "@/test-utils/axe";

describe("expectNoAxeViolations", () => {
  it("passes for an icon button that has a name", async () => {
    render(
      <button type="button" aria-label="Zamknij">
        <svg aria-hidden="true" />
      </button>,
    );

    await expectNoAxeViolations();
  });

  it("names the rule of an icon button that has no name", async () => {
    render(
      <button type="button">
        <svg aria-hidden="true" />
      </button>,
    );

    await expect(expectNoAxeViolations()).rejects.toThrow(/button-name/);
  });
});
