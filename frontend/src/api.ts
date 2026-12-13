export class ApiError extends Error {
  constructor(public status: number) { super(`HTTP ${status}`) }
}

const xsrf = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1]

export async function api<T = void>(path: string, method = 'GET', body?: object | URLSearchParams): Promise<T> {
  // Qualquer resposta do servidor entrega o cookie CSRF, inclusive um 401.
  if (method !== 'GET' && !xsrf()) await fetch('/api/me')
  const headers: Record<string, string> = {}
  const token = xsrf()
  if (token) headers['X-XSRF-TOKEN'] = decodeURIComponent(token)
  const json = body && !(body instanceof URLSearchParams)
  if (json) headers['Content-Type'] = 'application/json'
  const res = await fetch(path, { method, headers, body: json ? JSON.stringify(body) : (body as URLSearchParams | undefined) })
  if (!res.ok) throw new ApiError(res.status)
  const isJson = res.headers.get('content-type')?.includes('json')
  return (isJson ? await res.json() : undefined) as T
}

export type Me = { email: string; timezone: string; name: string; totalXp: number }
