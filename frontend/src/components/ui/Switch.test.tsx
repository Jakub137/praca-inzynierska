import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { Switch } from "@/components/ui/Switch";

const LABEL = "Inteligentne sugestie AI";
const DESCRIPTION = "Podpowiedzi kategorii przy dodawaniu transakcji.";

function renderSwitch(checked: boolean, disabled = false) {
  const onChange = vi.fn();
  render(
    <Switch
      label={LABEL}
      description={DESCRIPTION}
      checked={checked}
      onChange={onChange}
      disabled={disabled}
    />,
  );
  return { onChange };
}

function control(): HTMLElement {
  return screen.getByRole("switch", { name: LABEL });
}

describe("Switch", () => {
  it("is a switch named by the label and described by the description", () => {
    renderSwitch(true);

    const describedBy = control().getAttribute("aria-describedby") ?? "";
    expect(document.getElementById(describedBy)?.textContent).toBe(DESCRIPTION);
  });

  it("reports the state in aria-checked", () => {
    renderSwitch(true);
    expect(control().getAttribute("aria-checked")).toBe("true");
  });

  it("is off when not checked, and shows it by colour and position", () => {
    renderSwitch(false);

    expect(control().getAttribute("aria-checked")).toBe("false");
    expect(control().innerHTML).toContain("bg-input-border");
    expect(control().innerHTML).toContain("translate-x-0");
  });

  it("uses the brand colour and moves the thumb when on", () => {
    renderSwitch(true);

    expect(control().innerHTML).toContain("bg-brand");
    expect(control().innerHTML).toContain("translate-x-5");
  });

  it("is a button of type button that offers the opposite value on click", () => {
    const { onChange } = renderSwitch(false);

    fireEvent.click(control());

    expect(control().getAttribute("type")).toBe("button");
    expect(onChange).toHaveBeenCalledWith(true);
  });

  it("offers false when it is on", () => {
    const { onChange } = renderSwitch(true);

    fireEvent.click(control());

    expect(onChange).toHaveBeenCalledWith(false);
  });

  it("does nothing when disabled", () => {
    const { onChange } = renderSwitch(false, true);

    fireEvent.click(control());

    expect((control() as HTMLButtonElement).disabled).toBe(true);
    expect(onChange).not.toHaveBeenCalled();
  });
});
