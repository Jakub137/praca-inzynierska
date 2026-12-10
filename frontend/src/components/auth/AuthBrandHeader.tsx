import { LogoIcon } from "@/components/icons/LogoIcon";

export function AuthBrandHeader() {
  return (
    <div className="flex items-center gap-3">
      <LogoIcon className="size-10 text-brand" />
      <p className="text-2xl font-semibold text-ink">Saldo</p>
    </div>
  );
}
