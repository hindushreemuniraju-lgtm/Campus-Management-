const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ??
  (import.meta.env.PROD ? '/api/v1' : 'http://localhost:8080/api/v1');

const DEFAULT_TIMEOUT_MS = 12000;

export class ApiClientError extends Error {
  readonly status: number;
  readonly code: string;
  readonly isNetworkError: boolean;
  readonly isTimeout: boolean;

  constructor(
    message: string,
    opts: {
      status?: number;
      code?: string;
      isNetworkError?: boolean;
      isTimeout?: boolean;
    } = {},
  ) {
    super(message);
    this.name = 'ApiClientError';
    this.status = opts.status ?? 0;
    this.code = opts.code ?? 'UNKNOWN_ERROR';
    this.isNetworkError = Boolean(opts.isNetworkError);
    this.isTimeout = Boolean(opts.isTimeout);
  }
}

export function isAuthInvalidError(err: unknown): boolean {
  return err instanceof ApiClientError && err.status === 401;
}

let inflightCsrfPromise: Promise<string | null> | null = null;

function readCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
  return match ? decodeURIComponent(match[1]) : null;
}

async function fetchWithTimeout(
  url: string,
  options: RequestInit,
  timeoutMs = DEFAULT_TIMEOUT_MS,
): Promise<Response> {
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeoutMs);

  const externalSignal = options.signal;
  const onExternalAbort = () => controller.abort();
  if (externalSignal) {
    if (externalSignal.aborted) {
      controller.abort();
    } else {
      externalSignal.addEventListener('abort', onExternalAbort, { once: true });
    }
  }

  try {
    return await fetch(url, {
      ...options,
      signal: controller.signal,
    });
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      if (externalSignal?.aborted) {
        throw new ApiClientError('Request cancelled', { code: 'ABORTED', isNetworkError: true });
      }
      throw new ApiClientError(
        'Request timed out. Please verify the backend server is reachable and try again.',
        { code: 'TIMEOUT', isNetworkError: true, isTimeout: true },
      );
    }
    throw new ApiClientError(
      err instanceof Error ? err.message : 'Network connection unavailable.',
      { code: 'NETWORK_ERROR', isNetworkError: true },
    );
  } finally {
    window.clearTimeout(timer);
    if (externalSignal) {
      externalSignal.removeEventListener('abort', onExternalAbort);
    }
  }
}

export async function ensureCsrfToken(forceRefresh = false): Promise<string | null> {
  if (!forceRefresh) {
    const existing = readCookie('XSRF-TOKEN');
    if (existing) {
      return existing;
    }
  }
  if (inflightCsrfPromise) {
    return inflightCsrfPromise;
  }

  inflightCsrfPromise = (async () => {
    try {
      const res = await fetchWithTimeout(`${API_BASE_URL}/auth/csrf`, {
        method: 'GET',
        credentials: 'include',
      });
      const fromCookie = readCookie('XSRF-TOKEN');
      if (fromCookie) {
        return fromCookie;
      }
      if (res.ok) {
        const json = await res.json().catch(() => null);
        return json?.data?.token ?? null;
      }
      return null;
    } finally {
      inflightCsrfPromise = null;
    }
  })();

  return inflightCsrfPromise;
}

function buildHttpError(
  status: number,
  json: { code?: string; message?: string } | null,
): ApiClientError {
  const code = json?.code ?? `HTTP_${status}`;
  if (status === 401) {
    return new ApiClientError(
      json?.message ?? 'Your session has expired. Please sign in again.',
      { status, code },
    );
  }
  if (status === 403) {
    return new ApiClientError(
      json?.message ?? 'Access denied for your current role.',
      { status, code },
    );
  }
  if (status === 429) {
    return new ApiClientError(
      json?.message ?? 'Too many requests. Please wait and try again.',
      { status, code },
    );
  }
  if (status === 503) {
    return new ApiClientError(
      json?.message ?? 'Service temporarily unavailable. Please try again shortly.',
      { status, code },
    );
  }
  if (status >= 500) {
    return new ApiClientError(
      json?.message ?? 'Internal server error. Please try again.',
      { status, code },
    );
  }
  return new ApiClientError(json?.message ?? `Request failed (${status})`, { status, code });
}

export interface ApiRequestOptions extends RequestInit {
  timeoutMs?: number;
}

export async function apiRequest<T>(
  path: string,
  options: ApiRequestOptions = {},
  retryOnCsrfFailure = true,
): Promise<T> {
  const { timeoutMs, ...fetchOptions } = options;
  const method = (fetchOptions.method ?? 'GET').toUpperCase();
  const isMutation = method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS';
  const headers = new Headers(fetchOptions.headers);
  headers.set('Accept', 'application/json');

  if (isMutation) {
    const csrf = await ensureCsrfToken(false);
    if (csrf) {
      headers.set('X-XSRF-TOKEN', csrf);
    }
    if (!(fetchOptions.body instanceof FormData) && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
  }

  const response = await fetchWithTimeout(
    `${API_BASE_URL}${path}`,
    {
      ...fetchOptions,
      method,
      headers,
      credentials: 'include',
    },
    timeoutMs,
  );

  const json = await response.json().catch(() => null);

  // Only retry 403 when Spring Security specifically rejected a stale/missing CSRF token
  // before the request could reach any controller or commit any state change.
  if (
    response.status === 403 &&
    isMutation &&
    retryOnCsrfFailure &&
    json?.code === 'CSRF_INVALID'
  ) {
    const refreshedToken = await ensureCsrfToken(true);
    if (refreshedToken) {
      const retryHeaders = new Headers(headers);
      retryHeaders.set('X-XSRF-TOKEN', refreshedToken);
      const retryRes = await fetchWithTimeout(
        `${API_BASE_URL}${path}`,
        {
          ...fetchOptions,
          method,
          headers: retryHeaders,
          credentials: 'include',
        },
        timeoutMs,
      );
      const retryJson = await retryRes.json().catch(() => null);
      if (!retryRes.ok) {
        throw buildHttpError(retryRes.status, retryJson);
      }
      return retryJson.data as T;
    }
  }

  if (!response.ok) {
    if (response.status === 401 && path !== '/auth/login' && typeof window !== 'undefined') {
      window.dispatchEvent(new CustomEvent('smartcampus:session-expired'));
    } else if (
      response.status === 403 &&
      json?.code !== 'CSRF_INVALID' &&
      typeof window !== 'undefined'
    ) {
      window.dispatchEvent(new CustomEvent('smartcampus:forbidden-check'));
    }
    throw buildHttpError(response.status, json);
  }
  return json.data as T;
}

export function getApiBaseUrl(): string {
  return API_BASE_URL;
}
