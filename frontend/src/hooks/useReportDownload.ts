import { useState } from "react";
import { useToast } from "@/hooks/useToast";
import { getUserMessage } from "@/lib/api/errors";
import { readSessionToken } from "@/lib/auth/session";
import { saveBlob } from "@/lib/browser/saveBlob";
import type { ReportFile } from "@/lib/reports/loaders";

export const REPORT_DOWNLOADED_MESSAGE = "Plik został pobrany";
export const MISSING_SESSION_MESSAGE = "Sesja wygasła. Zaloguj się ponownie.";

export type DownloadState =
  | { readonly status: "idle" }
  | { readonly status: "loading" }
  | { readonly status: "error"; readonly message: string };

const IDLE: DownloadState = { status: "idle" };

export type UseReportDownloadResult = {
  readonly state: DownloadState;
  // Never rejects: a failure becomes the "error" state with a Polish message.
  readonly download: (
    load: (token: string) => Promise<ReportFile>,
  ) => Promise<void>;
};

export function useReportDownload(): UseReportDownloadResult {
  const { showToast } = useToast();
  const [state, setState] = useState<DownloadState>(IDLE);

  async function download(load: (token: string) => Promise<ReportFile>) {
    const token = readSessionToken();
    if (token === undefined) {
      setState({ status: "error", message: MISSING_SESSION_MESSAGE });
      return;
    }
    setState({ status: "loading" });
    try {
      const file = await load(token);
      saveBlob(file.blob, file.fileName);
      setState(IDLE);
      showToast(REPORT_DOWNLOADED_MESSAGE);
    } catch (error) {
      setState({ status: "error", message: getUserMessage(error) });
    }
  }

  return { state, download };
}
