import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { ThemeOptions } from "@/components/settings/ThemeOptions";
import type { Theme } from "@/types/api";

function renderOptions(value: Theme, disabled = false) {
  const onChange = vi.fn();
  render(
    <ThemeOptions value={value} onChange={onChange} disabled={disabled} />,
  );
  return { onChange };
}

function radio(name: RegExp): HTMLInputElement {
  return screen.getByRole("radio", { name }) as HTMLInputElement;
}

describe("ThemeOptions", () => {
  it("offers the three themes in a group named Motyw wyglądu", () => {
    renderOptions("LIGHT");

    const group = screen.getByRole("group", { name: "Motyw wyglądu" });
    expect(group).toBeTruthy();
    expect(
      screen
        .getAllByRole("radio")
        .map((item) => (item as HTMLInputElement).value),
    ).toEqual(["LIGHT", "DARK", "SYSTEM"]);
  });

  it("checks only the card of the current theme", () => {
    renderOptions("DARK");

    expect(radio(/Jasny/).checked).toBe(false);
    expect(radio(/Ciemny/).checked).toBe(true);
    expect(radio(/Systemowy/).checked).toBe(false);
  });

  it("gives the checked card the brand border and a check mark, the others a neutral one", () => {
    renderOptions("SYSTEM");

    const selected = radio(/Systemowy/).closest("label");
    const other = radio(/Jasny/).closest("label");
    expect(selected?.className).toContain("border-brand");
    expect(selected?.querySelector("svg")).not.toBeNull();
    expect(other?.className).toContain("border-button-border");
    expect(other?.querySelector("svg")).toBeNull();
  });

  it("reports the clicked theme", () => {
    const { onChange } = renderOptions("LIGHT");

    fireEvent.click(radio(/Ciemny/));

    expect(onChange).toHaveBeenCalledWith("DARK");
  });

  it("does not say that the dark look is in preparation", () => {
    renderOptions("LIGHT");

    expect(screen.queryByText(/w przygotowaniu/)).toBeNull();
    expect(
      screen
        .getByRole("group", { name: "Motyw wyglądu" })
        .hasAttribute("aria-describedby"),
    ).toBe(false);
  });

  it("disables the radios when disabled", () => {
    renderOptions("LIGHT", true);

    expect(radio(/Jasny/).disabled).toBe(true);
    expect(radio(/Ciemny/).disabled).toBe(true);
  });
});
