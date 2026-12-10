export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) {
    super(message)
  }
}

export async function api<T>(path: string, method = 'GET', body?: unknown, signal?: AbortSignal): Promise<T> {
  const headers = new Headers()
  if (method !== 'GET') {
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf', 'GET', undefined, signal)
    headers.set(csrf.headerName, csrf.token)
  }
  if (body !== undefined) headers.set('Content-Type', 'application/json')
  const response = await fetch('/api/v1' + path, {
    method, headers, signal, body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => ({})) as { code?: string; detail?: string }
    throw new ApiError(response.status, problem.code || 'REQUEST_FAILED', problem.detail || '请求失败，请稍后重试。')
  }
  if (response.status === 204) return undefined as T
  return await response.json() as T
}

export interface SessionAccount {
  id: string
  loginName: string
  role: 'USER' | 'ADMIN'
  status: 'ACTIVE' | 'BANNED'
}
