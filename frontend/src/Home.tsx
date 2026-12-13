import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Navigate, useNavigate } from 'react-router'
import { api, ApiError, type Me } from './api'
import s from './app.module.css'

export function Home() {
  const me = useQuery({ queryKey: ['me'], queryFn: () => api<Me>('/api/me') })
  const navigate = useNavigate()
  const client = useQueryClient()

  if (me.isPending) return <p className={s.state}>Carregando…</p>
  if (me.error instanceof ApiError && me.error.status === 401) return <Navigate to="/entrar" replace />
  if (me.error) return <p className={s.state}>Servidor indisponível. Recarregue a página.</p>

  const logout = async () => {
    await api('/api/auth/logout', 'POST')
    client.clear()
    navigate('/entrar')
  }

  return (
    <main className={s.home}>
      <header><strong>IRON.LOG</strong><button className={s.quiet} onClick={logout}>Sair</button></header>
      <h1>{me.data.name}</h1>
      <p className={s.xp}><b>{me.data.totalXp}</b> XP acumulado</p>
      <p className={s.muted}>{me.data.email}, fuso {me.data.timezone}</p>
    </main>
  )
}
