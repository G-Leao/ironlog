import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Suspense, useEffect, useRef, useState } from 'react'
import { Navigate, NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import { api, ApiError, type Me } from './api'
import { notify } from './messages'
import { Landing } from './Landing'
import s from './app.module.css'
import { ErrorRetry, Icon, Skeleton } from './ui'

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
  const [toast, setToast] = useState<number | null>(null)
  const [levelUp, setLevelUp] = useState<number | null>(null)
  const toastTimer = useRef<number>(undefined)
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
    const xpListener = (e: Event) => {
      const xp = (e as CustomEvent<number>).detail
      if (!xp) return
      setToast(xp)
      window.clearTimeout(toastTimer.current)
      toastTimer.current = window.setTimeout(() => setToast(null), 4000)
    }
    window.addEventListener('ironlog:xp', xpListener)
    return () => { window.removeEventListener('ironlog:message', listener); window.removeEventListener('ironlog:xp', xpListener); window.clearTimeout(timer.current); window.clearTimeout(toastTimer.current) }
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
    if (level.current != null && current > level.current) { notify('LEVEL_UP'); setLevelUp(current) }
    level.current = current
  }, [current])

  if (me.error instanceof ApiError && me.error.status === 401) {
    if (pathname === '/') return <Landing />
    return <Navigate to="/entrar" replace state={{ from: pathname + search }} />
  }
  if (me.error) return <div className={s.shell}><ErrorRetry text="Servidor indisponível." onRetry={() => me.refetch()} /></div>
  if (!me.data) return <div className={s.shell}><p className={s.logo}><img className={s.logoMark} src="/logo.svg" alt="" width="34" height="34" />IRON.LOG</p><Skeleton lines={4} label="Carregando" /></div>

  const logout = async () => {
    await api('/api/auth/logout', 'POST')
    client.clear()
    navigate('/entrar')
  }

  return (
    <div className={s.shell}>
      <header>
        <strong className={s.logo}><img className={s.logoMark} src="/logo.svg" alt="" width="34" height="34" />IRON.LOG</strong>
        <nav className={s.tabs} aria-label="Principal">
          <NavLink to="/" end><Icon name="home" />Início</NavLink>
          <NavLink to="/missoes"><Icon name="target" />Missões</NavLink>
          <NavLink to="/treinos"><Icon name="dumbbell" />Treinos</NavLink>
          <NavLink to="/desafios"><Icon name="flag" />Desafios</NavLink>
          <NavLink to="/progresso"><Icon name="chart" />Progresso</NavLink>
        </nav>
        <nav className={s.aux} aria-label="Conta">
          <NavLink to="/semana">Semana</NavLink>
          <NavLink to="/perfil">Perfil</NavLink>
          <button className={s.quiet} onClick={logout}>Sair</button>
        </nav>
      </header>
      {banner && <p className={s.banner} role="status">{banner}</p>}
      <main key={pathname} className={s.pageIn}><Suspense fallback={<Skeleton lines={5} />}><Outlet context={me.data} /></Suspense></main>
      {toast != null && <div className={s.toast} role="status">+{toast} XP<small>Registrado no seu nível.</small></div>}
      {levelUp != null && (
        <div className={s.levelUp} role="dialog" aria-modal="true" aria-label={`Você subiu para o nível ${levelUp}`}>
          <div className={s.levelUpCard}>
            <p>Novo nível</p><b>{levelUp}</b><span>Disciplina registrada</span>
            <button type="button" className={s.primary} autoFocus onClick={() => setLevelUp(null)}>Continuar</button>
          </div>
        </div>
      )}
    </div>
  )
}
