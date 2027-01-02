import { cleanup, render } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it } from 'vitest'
import { Privacy, Terms } from './Legal'

afterEach(() => cleanup())

describe('textos legais', () => {
  it('privacidade explica dados, cookies, direitos e exclusão', () => {
    const view = render(<MemoryRouter><Privacy /></MemoryRouter>)
    expect(view.getByText('Política de Privacidade')).toBeTruthy()
    expect(view.getByText(/cookies essenciais/)).toBeTruthy()
    expect(view.getByText(/exportar seus dados em JSON/)).toBeTruthy()
    expect(view.getByText(/conta pública de demonstração/)).toBeTruthy()
  })

  it('termos deixam claro que é gratuito, sem cobrança nem reembolso', () => {
    const view = render(<MemoryRouter><Terms /></MemoryRouter>)
    expect(view.getByText('Termos de Uso')).toBeTruthy()
    expect(view.getByText(/Não há plano pago, cobrança, assinatura/)).toBeTruthy()
    expect(view.getByText(/não substitui orientação médica/)).toBeTruthy()
  })
})
