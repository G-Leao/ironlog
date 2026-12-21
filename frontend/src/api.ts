export class ApiError extends Error {
  constructor(public status: number) { super(`HTTP ${status}`) }
}

const xsrf = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1]

export async function api<T = void>(path: string, method = 'GET', body?: object | URLSearchParams | FormData): Promise<T> {
  // Qualquer resposta do servidor entrega o cookie CSRF, inclusive um 401.
  if (method !== 'GET' && !xsrf()) await fetch('/api/me')
  const headers: Record<string, string> = {}
  const token = xsrf()
  if (token) headers['X-XSRF-TOKEN'] = decodeURIComponent(token)
  const raw = body instanceof URLSearchParams || body instanceof FormData
  const json = body && !raw
  if (json) headers['Content-Type'] = 'application/json'
  const res = await fetch(path, { method, headers, body: json ? JSON.stringify(body) : (body as BodyInit | undefined) })
  if (!res.ok) throw new ApiError(res.status)
  const isJson = res.headers.get('content-type')?.includes('json')
  return (isJson ? await res.json() : undefined) as T
}

export type Me = { email: string; timezone: string; name: string; totalXp: number; joinedAt: string }
export type Day = { weekday: number; kind: 'TRAINING' | 'REST' | 'UNPLANNED'; activities: string[] }
export const weekdays = ['Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado', 'Domingo']
export const activityNames: Record<string, string> = { CALISTHENICS: 'Calistenia', STRENGTH: 'Musculação', RUNNING: 'Corrida', JUDO: 'Judô', MOBILITY: 'Mobilidade', CUSTOM: 'Personalizada' }
