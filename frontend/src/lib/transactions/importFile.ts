// The same limit as in the backend (1 MB).
export const MAX_IMPORT_FILE_BYTES = 1_048_576;

export const MISSING_FILE_MESSAGE = "Wybierz plik CSV.";
export const FILE_TOO_LARGE_MESSAGE =
  "Plik jest za duży (maks. 1 MB). Podziel go na mniejsze pliki.";

export function validateImportFile(file: File | null): string | null {
  if (file === null) {
    return MISSING_FILE_MESSAGE;
  }
  return file.size <= MAX_IMPORT_FILE_BYTES ? null : FILE_TOO_LARGE_MESSAGE;
}
