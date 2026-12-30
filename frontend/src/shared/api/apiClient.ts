export const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
).replace(/\/+$/, '');

export interface ProblemDetailPayload {
  title?: string;
  detail?: string;
  status?: number;
  code?: string;
  retryAfterSeconds?: number;
  fields?: Record<string, string>;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly retryAfterSeconds?: number;
  readonly fields?: Record<string, string>;

  constructor(
    status: number,
    code: string,
    message: string,
    retryAfterSeconds?: number,
    fields?: Record<string, string>
  ) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.retryAfterSeconds = retryAfterSeconds;
    this.fields = fields;
  }
}

export function buildApiUrl(path: string): string {
  if (/^https?:\/\//i.test(path)) {
    return path;
  }
  const normalized = path.startsWith('/') ? path : `/${path}`;
  return `${API_BASE_URL}${normalized}`;
}

export async function requestJson<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response;
  try {
    response = await fetch(buildApiUrl(path), {
      ...init,
      headers: {
        Accept: 'application/json',
        ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
        ...(init?.headers || {})
      }
    });
  } catch {
    throw new ApiError(
      0,
      'NETWORK_ERROR',
      'Não foi possível conectar ao backend. Confirme se o Spring Boot está rodando em ' + API_BASE_URL + '.'
    );
  }

  if (response.ok) {
    return (await response.json()) as T;
  }

  let payload: ProblemDetailPayload = {};
  try {
    payload = (await response.json()) as ProblemDetailPayload;
  } catch {
    // Corpo não JSON
  }

  const retryHeader = response.headers.get('Retry-After');
  const retryAfter =
    payload.retryAfterSeconds ??
    (retryHeader && !Number.isNaN(Number(retryHeader)) ? Number(retryHeader) : undefined);

  const firstFieldError = payload.fields ? Object.values(payload.fields)[0] : undefined;
  const message =
    firstFieldError ||
    payload.detail ||
    `Erro na requisição (HTTP ${response.status}).`;

  throw new ApiError(
    response.status,
    payload.code || payload.title || `HTTP_${response.status}`,
    message,
    retryAfter,
    payload.fields
  );
}