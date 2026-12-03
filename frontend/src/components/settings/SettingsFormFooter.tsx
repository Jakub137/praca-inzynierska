import { Button } from "@/components/ui/Button";

const SAVING_LABEL = "Zapisywanie…";

type SettingsFormFooterProps = {
  // Id of the <form> in the active tab: the submit button sits here, outside of it.
  formId: string;
  submitLabel: string;
  isSubmitting: boolean;
  // False while there is nothing to save yet (e.g. the preferences are still loading).
  canSubmit?: boolean;
  onCancel: () => void;
};

export function SettingsFormFooter({
  formId,
  submitLabel,
  isSubmitting,
  canSubmit = true,
  onCancel,
}: SettingsFormFooterProps) {
  return (
    <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
      <Button variant="secondary" onClick={onCancel}>
        Anuluj
      </Button>
      <Button type="submit" form={formId} disabled={isSubmitting || !canSubmit}>
        {isSubmitting ? SAVING_LABEL : submitLabel}
      </Button>
    </div>
  );
}
