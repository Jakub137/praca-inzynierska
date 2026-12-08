import type { RefObject } from "react";
import { CurrencyPill } from "@/components/currency/CurrencyPill";
import { MenuIcon } from "@/components/icons/MenuIcon";
import { NotificationsBell } from "@/components/notifications/NotificationsBell";
import { FOCUS_RING } from "@/lib/focusRing";

type HeaderProps = {
  isMenuOpen: boolean;
  menuButtonRef: RefObject<HTMLButtonElement | null>;
  menuControlsId: string;
  onMenuClick: () => void;
};

export function Header({
  isMenuOpen,
  menuButtonRef,
  menuControlsId,
  onMenuClick,
}: HeaderProps) {
  return (
    <header className="flex h-16 items-center gap-2 border-b border-line bg-card px-2 sm:gap-3 sm:px-4 lg:px-8">
      <button
        ref={menuButtonRef}
        type="button"
        aria-label="Otwórz menu"
        aria-expanded={isMenuOpen}
        aria-controls={menuControlsId}
        onClick={onMenuClick}
        className={`flex size-11 items-center justify-center rounded-lg text-ink hover:bg-slate-100 lg:hidden ${FOCUS_RING}`}
      >
        <MenuIcon className="size-6" />
      </button>
      <span className="text-lg font-semibold text-ink max-sm:hidden lg:hidden">
        Saldo
      </span>
      <div className="ml-auto flex items-center gap-2">
        <CurrencyPill />
        <NotificationsBell />
      </div>
    </header>
  );
}
