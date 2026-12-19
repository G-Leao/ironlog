import { afterEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError } from './api'

afterEach(() => {
  vi.restoreAllMocks()
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
})

describe('api', () => {
  it('lê JSON sem buscar token em requisições GET', async () => {
    const f = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response('{"a":1}', { headers: { 'content-type': 'application/json' } }))
    expect(await api('/api/x')).toEqual({ a: 1 })
    expect(f).toHaveBeenCalledTimes(1)
  })

  it('busca o token CSRF antes de uma escrita e o envia no cabeçalho', async () => {
    const f = vi.spyOn(globalThis, 'fetch').mockImplementation(async url => {
      if (url === '/api/me') { document.cookie = 'XSRF-TOKEN=abc123'; return new Response(null, { status: 401 }) }
      return new Response(null, { status: 204 })
    })
    await api('/api/missions', 'POST', { title: 'x' })
    expect(f.mock.calls[0][0]).toBe('/api/me')
    expect(f.mock.calls[1][0]).toBe('/api/missions')
    expect((f.mock.calls[1][1]?.headers as Record<string, string>)['X-XSRF-TOKEN']).toBe('abc123')
  })

  it('transforma resposta de erro em ApiError com o status', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(null, { status: 429 }))
    await expect(api('/api/x')).rejects.toMatchObject({ status: 429 })
    await expect(api('/api/x')).rejects.toBeInstanceOf(ApiError)
  })
})
