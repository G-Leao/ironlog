import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { Auth } from './Auth'
import { Shell } from './Shell'

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

function open(path: string) {
  let logged = false
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (url === '/api/auth/login') { logged = true; return new Response(null, { status: 200 }) }
    if (url === '/api/me' && logged) return Response.json({ email: 'a@b.com' })
    return new Response(null, { status: 401 })
  }))
  return render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route element={<Shell />}>
            <Route path="/" element={<p>início</p>} />
            <Route path="/perfil" element={<p>tela do perfil</p>} />
          </Route>
          <Route path="/entrar" element={<Auth mode="login" />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('rotas', () => {
  it('mostra a landing para quem não entrou', async () => {
    const view = open('/')
    expect(await view.findByText('Disciplina que dá para medir.')).toBeTruthy()
  })

  it('entra na conta demo pelo botão', async () => {
    const view = open('/')
    fireEvent.click(await view.findByRole('button', { name: 'Ver demonstração' }))
    expect(await view.findByText('início')).toBeTruthy()
  })

  it('volta para a rota pedida depois do login', async () => {
    const view = open('/perfil')
    expect(await view.findByText('Entre para continuar.')).toBeTruthy()
    fireEvent.change(view.getByLabelText('E-mail'), { target: { value: 'a@b.com' } })
    fireEvent.change(view.getByLabelText('Senha'), { target: { value: 'senha-de-teste' } })
    fireEvent.click(view.getByRole('button', { name: 'Entrar' }))
    expect(await view.findByText('tela do perfil')).toBeTruthy()
  })
})
