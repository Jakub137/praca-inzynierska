import { Button } from "@/components/ui/Button";
import { saveBlob } from "@/lib/browser/saveBlob";
import {
  IMPORT_TEMPLATE,
  IMPORT_TEMPLATE_FILE_NAME,
} from "@/lib/transactions/importTemplate";

type ImportFormatHelpProps = {
  // The file input points at this id with aria-describedby.
  id: string;
};

function downloadTemplate() {
  const blob = new Blob([IMPORT_TEMPLATE], { type: "text/csv;charset=utf-8" });
  saveBlob(blob, IMPORT_TEMPLATE_FILE_NAME);
}

export function ImportFormatHelp({ id }: ImportFormatHelpProps) {
  return (
    <div className="flex flex-col gap-3">
      <div id={id} className="flex flex-col gap-2 text-sm text-muted">
        <p>
          Plik CSV w kodowaniu UTF-8, kolumny rozdzielone średnikiem. Pierwszy
          wiersz:
        </p>
        <p className="font-mono wrap-break-word text-ink">
          Date;Type;Category;Description;Original Amount;Currency
        </p>
        <ul className="list-disc pl-5">
          <li>data: RRRR-MM-DD,</li>
          <li>typ: INCOME (przychód) albo EXPENSE (wydatek),</li>
          <li>
            nieznana kategoria trafi do „Inne wydatki” lub „Inne przychody”,
          </li>
          <li>opis: najwyżej 100 znaków,</li>
          <li>kwota z przecinkiem, np. 1234,56,</li>
          <li>waluta: PLN, EUR, USD, GBP albo CHF.</li>
        </ul>
        <p>
          Limit: 1000 transakcji i 1 MB. Możesz też wgrać plik z eksportu CSV. W
          przykładowym pliku zastąp wiersze własnymi, inaczej zostaną
          zaimportowane.
        </p>
      </div>
      <Button
        variant="secondary"
        onClick={downloadTemplate}
        className="self-start"
      >
        Pobierz przykładowy plik CSV
      </Button>
    </div>
  );
}
