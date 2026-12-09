"use client";

import {
  type ChangeEvent,
  type FormEvent,
  type RefObject,
  useEffect,
  useId,
  useRef,
  useState,
} from "react";
import { AlertCircleIcon } from "@/components/icons/AlertCircleIcon";
import { SpinnerIcon } from "@/components/icons/SpinnerIcon";
import { ImportFormatHelp } from "@/components/transactions/ImportFormatHelp";
import { ImportRowErrorList } from "@/components/transactions/ImportRowErrorList";
import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Modal } from "@/components/ui/Modal";
import {
  ApiError,
  getUserMessage,
  RequestTimeoutError,
} from "@/lib/api/errors";
import { FOCUS_RING } from "@/lib/focusRing";
import { validateImportFile } from "@/lib/transactions/importFile";
import { IMPORT_TIMEOUT_MESSAGE } from "@/lib/transactions/importMessages";
import type { ImportRowError } from "@/types/api";

const IMPORTING_LABEL = "Importowanie…";

type ImportFailure = {
  readonly summary: string;
  readonly rowErrors: readonly ImportRowError[];
};

type ImportTransactionsDialogProps = {
  onClose: () => void;
  // Rejects with the failure: the dialog stays open and shows it.
  onImport: (file: File) => Promise<void>;
  returnFocusRef?: RefObject<HTMLElement | null>;
};

function toImportFailure(error: unknown): ImportFailure {
  if (error instanceof RequestTimeoutError) {
    return { summary: IMPORT_TIMEOUT_MESSAGE, rowErrors: [] };
  }
  const rowErrors =
    error instanceof ApiError ? (error.problem?.rowErrors ?? []) : [];
  return { summary: getUserMessage(error), rowErrors };
}

export function ImportTransactionsDialog({
  onClose,
  onImport,
  returnFocusRef,
}: ImportTransactionsDialogProps) {
  const formId = useId();
  const inputId = useId();
  const helpId = useId();
  const fileErrorId = useId();
  const inputRef = useRef<HTMLInputElement>(null);
  const alertRef = useRef<HTMLDivElement>(null);
  const isImportingRef = useRef(false);
  const [file, setFile] = useState<File | null>(null);
  const [fileError, setFileError] = useState<string | null>(null);
  const [failure, setFailure] = useState<ImportFailure | null>(null);
  const [isImporting, setIsImporting] = useState(false);

  // After a failed request the focus moves to the message, not to the button that was just disabled.
  useEffect(() => {
    if (failure !== null) {
      alertRef.current?.focus();
    }
  }, [failure]);

  function selectFile(event: ChangeEvent<HTMLInputElement>) {
    setFile(event.target.files?.[0] ?? null);
    setFileError(null);
    setFailure(null);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    // The ref stops a second submit in the same tick, before the state disables the button.
    if (isImportingRef.current) {
      return;
    }
    const validationError = validateImportFile(file);
    setFileError(validationError);
    setFailure(null);
    if (file === null || validationError !== null) {
      inputRef.current?.focus();
      return;
    }
    isImportingRef.current = true;
    setIsImporting(true);
    try {
      await onImport(file);
    } catch (error) {
      setFailure(toImportFailure(error));
    } finally {
      isImportingRef.current = false;
      setIsImporting(false);
    }
  }

  const footer = (
    <div className="flex flex-col gap-3 sm:flex-row sm:justify-end">
      <Button variant="secondary" onClick={onClose}>
        Anuluj
      </Button>
      <Button
        type="submit"
        form={formId}
        disabled={isImporting}
        aria-busy={isImporting}
        className="inline-flex items-center justify-center gap-2"
      >
        {isImporting && (
          <SpinnerIcon className="size-4 animate-spin motion-reduce:animate-none" />
        )}
        {isImporting ? IMPORTING_LABEL : "Importuj"}
      </Button>
    </div>
  );

  const borderClass =
    fileError === null ? "border-input-border" : "border-danger";

  return (
    <Modal
      open
      onClose={onClose}
      title="Importuj transakcje z CSV"
      description="Wybierz plik z historią transakcji."
      initialFocusRef={inputRef}
      returnFocusRef={returnFocusRef}
      footer={footer}
    >
      <div className="flex flex-col gap-4">
        {failure !== null && (
          <div className="flex flex-col gap-2">
            <Alert variant="error" ref={alertRef}>
              {failure.summary}
            </Alert>
            {failure.rowErrors.length > 0 && (
              <ImportRowErrorList errors={failure.rowErrors} />
            )}
          </div>
        )}
        <form id={formId} noValidate onSubmit={(event) => void submit(event)}>
          <label htmlFor={inputId} className="text-sm font-medium text-ink">
            Plik CSV
          </label>
          <input
            ref={inputRef}
            id={inputId}
            type="file"
            accept=".csv,text/csv"
            disabled={isImporting}
            onChange={selectFile}
            aria-invalid={fileError !== null}
            aria-describedby={
              fileError === null ? helpId : `${fileErrorId} ${helpId}`
            }
            className={`mt-1 block min-h-11 w-full rounded-lg border bg-card p-1 text-sm text-ink file:mr-3 file:min-h-9 file:rounded-md file:border-0 file:bg-slate-100 file:px-3 file:text-sm file:font-medium file:text-ink disabled:cursor-not-allowed disabled:opacity-60 ${borderClass} ${FOCUS_RING}`}
          />
          <p
            id={fileErrorId}
            aria-live="polite"
            className="mt-1 flex min-h-5 items-start gap-1 text-sm text-danger"
          >
            {fileError !== null && (
              <>
                <AlertCircleIcon className="mt-0.5 size-4 shrink-0" />
                {fileError}
              </>
            )}
          </p>
        </form>
        <ImportFormatHelp id={helpId} />
      </div>
    </Modal>
  );
}
