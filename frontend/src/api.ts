export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) {
    super(message)
  }
}

export async function api<T>(path: string, method = 'GET', body?: unknown, signal?: AbortSignal): Promise<T> {
  const response = await request(path, method, body, signal)
  if (response.status === 204) return undefined as T
  return await response.json() as T
}

export async function apiPng(path: string, method = 'GET', body?: unknown, signal?: AbortSignal): Promise<Blob> {
  const response = await request(path, method, body, signal)
  if (!response.headers.get('Content-Type')?.startsWith('image/png')) throw new Error('服务未返回 PNG 图片。')
  return await response.blob()
}

async function request(path: string, method: string, body?: unknown, signal?: AbortSignal): Promise<Response> {
  const headers = new Headers()
  if (method !== 'GET') {
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf', 'GET', undefined, signal)
    headers.set(csrf.headerName, csrf.token)
  }
  const multipart = body instanceof FormData
  if (body !== undefined && !multipart) headers.set('Content-Type', 'application/json')
  const response = await fetch('/api/v1' + path, {
    method, headers, signal, body: multipart ? body : body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => ({})) as { code?: string; detail?: string }
    throw new ApiError(response.status, problem.code || 'REQUEST_FAILED', problem.detail || '请求失败，请稍后重试。')
  }
  return response
}

export interface SessionAccount {
  id: string
  loginName: string
  role: 'USER' | 'ADMIN'
  status: 'ACTIVE' | 'BANNED'
}

interface Credentials {
  loginName: string
  password: string
}

export const auth = {
  register(credentials: Credentials, signal: AbortSignal) {
    return api<SessionAccount>('/auth/register', 'POST', credentials, signal)
  },
  login(credentials: Credentials, role: SessionAccount['role'], signal: AbortSignal) {
    const path = role === 'ADMIN' ? '/admin/auth/login' : '/auth/login'
    return api<SessionAccount>(path, 'POST', credentials, signal)
  },
  current() {
    return api<SessionAccount>('/auth/me', 'GET', undefined, AbortSignal.timeout(10000))
  },
}
