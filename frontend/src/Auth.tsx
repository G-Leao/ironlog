import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useLocation, useNavigate } from 'react-router'
import { z } from 'zod'
import { api, ApiError } from './api'
import s from './app.module.css'

type Mode = 'login' | 'register' | 'forgot' | 'reset'
type Field = 'name' | 'email' | 'password'
const screens: Record<Mode, { title: string; action: string; fields: Field[] }> = {
  login: { title: 'Entrar', action: 'Entrar', fields: ['email', 'password'] },
  register: { title: 'Criar conta', action: 'Criar conta', fields: ['name', 'email', 'password'] },
  forgot: { title: 'Recuperar senha', action: 'Enviar link', fields: ['email'] },
  reset: { title: 'Nova senha', action: 'Salvar senha', fields: ['password'] },
}
const rules = {
  name: z.string().trim().min(1, 'Informe seu nome.').max(80, 'Use até 80 caracteres.'),
  email: z.email('Informe um e-mail válido.'),
  password: z.string().min(10, 'Use ao menos 10 caracteres.').max(128, 'Use até 128 caracteres.'),
}
const labels = { name: 'Nome', email: 'E-mail', password: 'Senha' }
const types = { name: 'text', email: 'email', password: 'password' }
const autocomplete = { name: 'name', email: 'email' } as const

export function Auth({ mode }: { mode: Mode }) {
  const { title, action, fields } = screens[mode]
  const schema = z.object(Object.fromEntries(fields.map(f =>
    [f, mode === 'login' && f === 'password' ? z.string().min(1, 'Informe a senha.') : rules[f]])))
  const form = useForm<Record<string, string>>({ resolver: zodResolver(schema) as never })
  const [message, setMessage] = useState('')
  const navigate = useNavigate()
  const { hash, state } = useLocation()
  const from = (state as { from?: string } | null)?.from
  const [visible, setVisible] = useState(false)
  const client = useQueryClient()

  const login = async (email: string, password: string) => {
    await api('/api/auth/login', 'POST', new URLSearchParams({ username: email, password }))
    client.clear()
    navigate(from ?? '/', { replace: true })
  }

  const submit = form.handleSubmit(async v => {
    setMessage('')
    try {
      if (mode === 'login') await login(v.email, v.password)
      if (mode === 'register') {
        await api('/api/auth/register', 'POST', { ...v, timezone: Intl.DateTimeFormat().resolvedOptions().timeZone })
        await login(v.email, v.password)
      }
      if (mode === 'forgot') {
        await api('/api/auth/password/forgot', 'POST', v)
        setMessage('Se o e-mail estiver cadastrado, o link chega em instantes.')
      }
      if (mode === 'reset') {
        const token = new URLSearchParams(hash.slice(1)).get('token') ?? ''
        await api('/api/auth/password/reset', 'POST', { token, password: v.password })
        setMessage('Senha salva. Você já pode entrar.')
      }
    } catch (e) {
      const status = e instanceof ApiError ? e.status : 0
      setMessage(
        status === 401 ? 'E-mail ou senha incorretos.' :
        status === 429 ? 'Muitas tentativas. Aguarde 15 minutos.' :
        status === 409 ? 'Não foi possível criar a conta com esse e-mail.' :
        status === 400 && mode === 'reset' ? 'Link inválido ou expirado. Peça outro.' :
        'Não foi possível concluir. Verifique a conexão e tente de novo.')
    }
  })

  return (
    <main className={s.auth}>
      <header className={s.brand}>
        <img className={s.brandMark} src="/logo.svg" alt="Logo IRON.LOG" width="72" height="72" />
        <strong>IRON.LOG</strong>
        <p>Não importa o nível em que você começa. O que importa é o que você constrói a partir dele.</p>
      </header>
      <form className={s.form} onSubmit={submit} noValidate>
        <h1>{title}</h1>
        {mode === 'login' && from && <p className={s.notice}>Entre para continuar.</p>}
        {fields.map(f => (
          <div key={f}>
            <label>{labels[f]}
              <input type={f === 'password' && visible ? 'text' : types[f]} {...form.register(f)}
                autoComplete={f === 'password' ? (mode === 'login' ? 'current-password' : 'new-password') : autocomplete[f]}
                inputMode={f === 'email' ? 'email' : undefined}
                aria-invalid={!!form.formState.errors[f]} aria-describedby={`${f}-error`} />
            </label>
            {f === 'password' && (
              <button type="button" className={s.toggle} onClick={() => setVisible(!visible)}>
                {visible ? 'Ocultar senha' : 'Mostrar senha'}
              </button>
            )}
            <span id={`${f}-error`} role="alert" className={form.formState.errors[f] ? s.fieldError : undefined}>{form.formState.errors[f]?.message}</span>
          </div>
        ))}
        {mode === 'register' && <p className={s.notice}>Ao criar a conta, você concorda com os <Link to="/termos">Termos de Uso</Link> e a <Link to="/privacidade">Política de Privacidade</Link>.</p>}
        <button disabled={form.formState.isSubmitting}>{action}</button>
        <p role="status">{message}</p>
        <nav>
          {mode !== 'login' && <Link to="/entrar">Entrar</Link>}
          {mode === 'login' && <><Link to="/cadastro">Criar conta</Link><Link to="/esqueci">Esqueci a senha</Link></>}
        </nav>
      </form>
    </main>
  )
}
