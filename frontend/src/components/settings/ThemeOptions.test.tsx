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
    expect(other?.className).toContain("border-slate-300");
    expect(other?.querySelector("svg")).toBeNull();
  });

  it("reports the clicked theme", () => {
    const { onChange } = renderOptions("LIGHT");

    fireEvent.click(radio(/Ciemny/));

    expect(onChange).toHaveBeenCalledWith("DARK");
  });

  it("explains that the dark look is not ready and ties the note to the group", () => {
    renderOptions("LIGHT");

    const group = screen.getByRole("group", { name: "Motyw wyglądu" });
    const note = document.getElementById(
      group.getAttribute("aria-describedby") ?? "",
    );
    expect(note?.textContent).toContain("jest w przygotowaniu");
  });

  it("disables the radios when disabled", () => {
    renderOptions("LIGHT", true);

    expect(radio(/Jasny/).disabled).toBe(true);
    expect(radio(/Ciemny/).disabled).toBe(true);
  });
});
