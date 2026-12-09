import { useToast } from "@/hooks/useToast";
import { RequestTimeoutError } from "@/lib/api/errors";
import { importTransactions } from "@/lib/api/transactions";
import { readSessionToken } from "@/lib/auth/session";
import { formatImportedMessage } from "@/lib/transactions/importMessages";

type UseImportTransactionsOptions = {
  // Runs after the import succeeded and before the toast: closes the dialog and reloads the list.
  onImported: () => void;
  // The server may still finish the import, so the list is reloaded.
  onTimeout: () => void;
};

// The returned function rejects when the import fails: the dialog shows the message.
export function useImportTransactions({
  onImported,
  onTimeout,
}: UseImportTransactionsOptions): (file: File) => Promise<void> {
  const { showToast } = useToast();

  return async function importFile(file) {
    const token = readSessionToken();
    if (token === undefined) {
      throw new Error("Missing session token");
    }
    const result = await importTransactions(token, file).catch(
      (error: unknown) => {
        if (error instanceof RequestTimeoutError) {
          onTimeout();
        }
        throw error;
      },
    );
    onImported();
    showToast(formatImportedMessage(result.importedCount));
  };
}
