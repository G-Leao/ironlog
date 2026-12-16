import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Navigate, NavLink, Outlet, useNavigate } from 'react-router'
import { api, ApiError, type Me } from './api'
import s from './app.module.css'

export function Shell() {
  const me = useQuery({ queryKey: ['me'], queryFn: () => api<Me>('/api/me') })
  const navigate = useNavigate()
  const client = useQueryClient()

  if (me.error instanceof ApiError && me.error.status === 401) return <Navigate to="/entrar" replace />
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
        <nav className={s.tabs}>
          <NavLink to="/" end>Início</NavLink>
          <NavLink to="/missoes">Missões</NavLink>
          <NavLink to="/treinos">Treinos</NavLink>
          <NavLink to="/desafios">Desafios</NavLink>
          <NavLink to="/semana">Semana</NavLink>
          <NavLink to="/perfil">Perfil</NavLink>
        </nav>
        <button className={s.quiet} onClick={logout}>Sair</button>
      </header>
      <main><Outlet context={me.data} /></main>
    </div>
  )
}
