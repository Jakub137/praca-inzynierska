import { ApiError, NetworkError, RequestTimeoutError } from "@/lib/api/errors";
import { PUBLIC_AUTH_API_PATHS } from "@/lib/auth/constants";
import { notifyUnauthorized } from "@/lib/auth/events";
import type { ProblemDetail } from "@/types/api";

export const REQUEST_TIMEOUT_MS = 5000;
// A report is built or streamed by the server, so a download gets a longer limit than a JSON call.
export const DOWNLOAD_TIMEOUT_MS = 60000;

const HTTP_NO_CONTENT = 204;
const HTTP_UNAUTHORIZED = 401;
const DOWNLOAD_ACCEPT = "*/*";

type HttpMethod = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";

export type RequestOptions = {
  readonly method?: HttpMethod;
  readonly body?: unknown;
  readonly token?: string;
};

type TransportOptions = RequestOptions & {
  readonly accept?: string;
  readonly timeoutMs?: number;
};

function getBaseUrl(): string {
  const baseUrl = process.env.NEXT_PUBLIC_API_URL;
  if (!baseUrl) {
    throw new Error("NEXT_PUBLIC_API_URL is not set");
  }
  return baseUrl.replace(/\/+$/, "");
}

function buildHeaders(options: TransportOptions): Record<string, string> {
  const headers: Record<string, string> = {
    Accept: options.accept ?? "application/json",
  };
  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  if (options.token) {
    headers.Authorization = `Bearer ${options.token}`;
  }
  return headers;
}

function isTimeoutError(error: unknown): boolean {
  return (
    typeof error === "object" &&
    error !== null &&
    "name" in error &&
    error.name === "TimeoutError"
  );
}

function toTransportError(error: unknown): Error {
  return isTimeoutError(error) ? new RequestTimeoutError() : new NetworkError();
}

function isPublicAuthPath(path: string): boolean {
  const pathname = path.split("?")[0];
  return PUBLIC_AUTH_API_PATHS.some((publicPath) => publicPath === pathname);
}

async function send(url: string, options: TransportOptions): Promise<Response> {
  try {
    return await fetch(url, {
      method: options.method ?? "GET",
      headers: buildHeaders(options),
      body:
        options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: AbortSignal.timeout(options.timeoutMs ?? REQUEST_TIMEOUT_MS),
    });
  } catch (error) {
    throw toTransportError(error);
  }
}

async function parseProblem(
  response: Response,
): Promise<ProblemDetail | undefined> {
  try {
    return (await response.json()) as ProblemDetail;
  } catch {
    return undefined;
  }
}

export type ApiResult<T> = {
  readonly status: number;
  readonly data: T;
};

// Same as apiRequest, but also tells the success status (e.g. 201 created vs 200 updated).
export async function apiRequestWithStatus<T>(
  path: string,
  options: RequestOptions = {},
): Promise<ApiResult<T>> {
  const response = await send(`${getBaseUrl()}${path}`, options);
  if (!response.ok) {
    if (response.status === HTTP_UNAUTHORIZED && !isPublicAuthPath(path)) {
      notifyUnauthorized();
    }
    throw new ApiError(response.status, await parseProblem(response));
  }
  if (response.status === HTTP_NO_CONTENT) {
    return { status: response.status, data: undefined as T };
  }
  return { status: response.status, data: (await response.json()) as T };
}

export async function apiRequest<T>(
  path: string,
  options: RequestOptions = {},
): Promise<T> {
  const { data } = await apiRequestWithStatus<T>(path, options);
  return data;
}

export type ApiDownload = {
  readonly blob: Blob;
  // The raw header; the file name is read from it by lib/reports/fileName.ts.
  readonly contentDisposition: string | null;
};

async function readBlob(response: Response): Promise<Blob> {
  try {
    return await response.blob();
  } catch (error) {
    throw toTransportError(error);
  }
}

// Same error rules as apiRequest, but a success body is a file, not JSON.
// The time limit also covers reading the body.
export async function apiDownload(
  path: string,
  token: string,
): Promise<ApiDownload> {
  const response = await send(`${getBaseUrl()}${path}`, {
    token,
    accept: DOWNLOAD_ACCEPT,
    timeoutMs: DOWNLOAD_TIMEOUT_MS,
  });
  if (!response.ok) {
    if (response.status === HTTP_UNAUTHORIZED) {
      notifyUnauthorized();
    }
    throw new ApiError(response.status, await parseProblem(response));
  }
  return {
    blob: await readBlob(response),
    contentDisposition: response.headers.get("Content-Disposition"),
  };
}
