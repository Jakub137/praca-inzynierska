import { useEffect, useRef } from "react";
import { SpinnerIcon } from "@/components/icons/SpinnerIcon";
import { Button } from "@/components/ui/Button";

const LOADING_LABEL = "Pobieranie…";

type ReportDownloadButtonProps = {
  label: string;
  loading: boolean;
  variant: "primary" | "secondary";
  onClick: () => void;
};

// While loading the button is disabled, so a second click cannot start a second download.
export function ReportDownloadButton({
  label,
  loading,
  variant,
  onClick,
}: ReportDownloadButtonProps) {
  const buttonRef = useRef<HTMLButtonElement>(null);
  const wasLoadingRef = useRef(false);

  // A disabled button loses the focus (the browser moves it to <body>);
  // give it back when the download ends, so the keyboard user keeps the place.
  useEffect(() => {
    if (
      wasLoadingRef.current &&
      !loading &&
      document.activeElement === document.body
    ) {
      buttonRef.current?.focus();
    }
    wasLoadingRef.current = loading;
  }, [loading]);

  return (
    <Button
      ref={buttonRef}
      variant={variant}
      disabled={loading}
      aria-busy={loading}
      onClick={onClick}
      className="inline-flex items-center justify-center gap-2 self-start"
    >
      {loading && (
        <SpinnerIcon className="size-4 animate-spin motion-reduce:animate-none" />
      )}
      {loading ? LOADING_LABEL : label}
    </Button>
  );
}
