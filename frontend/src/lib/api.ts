import type { CheckOutcome, Monitor, MonitorDetail, MonitorRequest, StatusPage } from './types'

const TOKEN_KEY = 'pantau.token'

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly fields: Record<string, string> = {},
  ) {
    super(message)
  }
}

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token: string | null): void {
  if (token) localStorage.setItem(TOKEN_KEY, token)
  else localStorage.removeItem(TOKEN_KEY)
}

async function request<T>(path: string, init: RequestInit = {}, admin = false): Promise<T> {
  const headers = new Headers(init.headers)
  if (init.body) headers.set('Content-Type', 'application/json')
  if (admin) {
    const token = getToken()
    if (token) headers.set('Authorization', `Bearer ${token}`)
  }
  const response = await fetch(path, { ...init, headers })
  if (!response.ok) {
    let body: { error?: string; fields?: Record<string, string> } = {}
    try {
      body = await response.json()
    } catch {
      // not JSON; fall back to the status text
    }
    throw new ApiError(response.status, body.error ?? response.statusText, body.fields ?? {})
  }
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

const json = (body: unknown): RequestInit => ({ body: JSON.stringify(body) })

export const api = {
  status: () => request<StatusPage>('/api/status'),
  monitorDetail: (slug: string) => request<MonitorDetail>(`/api/status/${encodeURIComponent(slug)}`),
  checkToken: () => request<{ ok: boolean }>('/api/auth', {}, true),
  monitors: () => request<Monitor[]>('/api/monitors', {}, true),
  createMonitor: (body: MonitorRequest) => request<Monitor>('/api/monitors', { method: 'POST', ...json(body) }, true),
  updateMonitor: (id: number, body: MonitorRequest) =>
    request<Monitor>(`/api/monitors/${id}`, { method: 'PUT', ...json(body) }, true),
  deleteMonitor: (id: number) => request<void>(`/api/monitors/${id}`, { method: 'DELETE' }, true),
  pause: (id: number) => request<Monitor>(`/api/monitors/${id}/pause`, { method: 'POST' }, true),
  resume: (id: number) => request<Monitor>(`/api/monitors/${id}/resume`, { method: 'POST' }, true),
  checkNow: (id: number) => request<CheckOutcome>(`/api/monitors/${id}/check`, { method: 'POST' }, true),
}
