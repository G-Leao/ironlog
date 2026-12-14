import { useQuery } from '@tanstack/react-query'
import { Link, useOutletContext } from 'react-router'
import { activityNames, api, type Day, type Me } from './api'
import s from './app.module.css'

export function Home() {
  const me = useOutletContext<Me>()
  const week = useQuery({ queryKey: ['week'], queryFn: () => api<Day[]>('/api/availability') })
  const short = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone: me.timezone }).format(new Date())
  const weekday = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].indexOf(short) + 1
  const today = week.data?.find(d => d.weekday === weekday)

  return (
    <>
      <h1>{me.name}</h1>
      <p className={s.xp}><b>{me.totalXp}</b> XP acumulado</p>
      <h2>Hoje</h2>
      <p>{week.isPending ? 'Carregando…' :
        week.isError ? 'Não foi possível carregar sua semana.' :
        today?.kind === 'TRAINING' ? today.activities.map(a => activityNames[a]).join(', ') :
        today?.kind === 'REST' ? 'Descanso planejado.' :
        <>Nada planejado. <Link to="/semana">Montar minha semana</Link></>}</p>
    </>
  )
}
