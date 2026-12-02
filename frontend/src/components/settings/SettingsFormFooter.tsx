import { Button } from "@/components/ui/Button";

const SAVING_LABEL = "Zapisywanie…";

type SettingsFormFooterProps = {
  // Id of the <form> in the active tab: the submit button sits here, outside of it.
  formId: string;
  submitLabel: string;
  isSubmitting: boolean;
  onCancel: () => void;
};

export function SettingsFormFooter({
  formId,
  submitLabel,
  isSubmitting,
  onCancel,
}: SettingsFormFooterProps) {
  return (
    <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
      <Button variant="secondary" onClick={onCancel}>
        Anuluj
      </Button>
      <Button type="submit" form={formId} disabled={isSubmitting}>
        {isSubmitting ? SAVING_LABEL : submitLabel}
      </Button>
    </div>
  );
}
