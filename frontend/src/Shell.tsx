import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Suspense, useEffect, useRef, useState } from 'react'
import { Navigate, NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import { api, ApiError, type Me } from './api'
import { notify } from './messages'
import { Landing } from './Landing'
import s from './app.module.css'

type Msg = { text: string } | undefined

export function Shell() {
  const me = useQuery({ queryKey: ['me'], queryFn: () => api<Me>('/api/me') })
  const progression = useQuery({ queryKey: ['progression'], queryFn: () => api<{ level: number }>('/api/progression'), enabled: !!me.data })
  const achievements = useQuery({ queryKey: ['achievements'], queryFn: () => api<{ code: string; name: string; earnedAt: string | null }[]>('/api/achievements'), enabled: !!me.data })
  const earned = useRef<Set<string> | null>(null)
  const navigate = useNavigate()
  const { pathname, search } = useLocation()
  const client = useQueryClient()
  const [banner, setBanner] = useState('')
  const timer = useRef<number>(undefined)
  const level = useRef<number | null>(null)

  const show = (text: string) => {
    setBanner(text)
    window.clearTimeout(timer.current)
    timer.current = window.setTimeout(() => setBanner(''), 9000)
  }

  const email = me.data?.email
  useEffect(() => {
    if (!email) return
    api<Msg>('/api/messages/open').then(m => m && show(m.text)).catch(() => {})
    const listener = (e: Event) => {
      api<Msg>(`/api/messages?context=${(e as CustomEvent<string>).detail}`).then(m => m && show(m.text)).catch(() => {})
    }
    window.addEventListener('ironlog:message', listener)
    return () => { window.removeEventListener('ironlog:message', listener); window.clearTimeout(timer.current) }
  }, [email])

  const list = achievements.data
  useEffect(() => {
    if (!list) return
    const now = new Set(list.filter(a => a.earnedAt).map(a => a.code))
    if (earned.current) {
      const added = list.filter(a => now.has(a.code) && !earned.current!.has(a.code))
      if (added.length) show(`Conquista registrada: ${added.map(a => a.name).join(', ')}.`)
    }
    earned.current = now
  }, [list])

  const current = progression.data?.level
  useEffect(() => {
    if (current == null) return
    if (level.current != null && current > level.current) notify('LEVEL_UP')
    level.current = current
  }, [current])

  if (me.error instanceof ApiError && me.error.status === 401) {
    if (pathname === '/') return <Landing />
    return <Navigate to="/entrar" replace state={{ from: pathname + search }} />
  }
  if (me.error) return <p className={s.state}>Servidor indisponível. Recarregue a página.</p>
  if (!me.data) return <p className={s.state}>Carregando…</p>

  const logout = async () => {
    await api('/api/auth/logout', 'POST')
    client.clear()
    navigate('/entrar')
  }

  return (
    <div className={s.shell}>
      <header>
        <strong>IRON.LOG</strong>
        <nav className={s.tabs} aria-label="Principal">
          <NavLink to="/" end>Início</NavLink>
          <NavLink to="/missoes">Missões</NavLink>
          <NavLink to="/treinos">Treinos</NavLink>
          <NavLink to="/desafios">Desafios</NavLink>
          <NavLink to="/progresso">Progresso</NavLink>
        </nav>
        <nav className={s.aux} aria-label="Conta">
          <NavLink to="/semana">Semana</NavLink>
          <NavLink to="/perfil">Perfil</NavLink>
          <button className={s.quiet} onClick={logout}>Sair</button>
        </nav>
      </header>
      {banner && <p className={s.banner} role="status">{banner}</p>}
      <main><Suspense fallback={<p className={s.state}>Carregando…</p>}><Outlet context={me.data} /></Suspense></main>
    </div>
  )
}
