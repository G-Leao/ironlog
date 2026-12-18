import { useQuery } from '@tanstack/react-query'
import { Link, useOutletContext } from 'react-router'
import { activityNames, api, type Day, type Me } from './api'
import s from './app.module.css'

type Progression = { totalXp: number; level: number; rank: string; levelStartXp: number; nextLevelXp: number
  history: { amount: number; reason: string; createdAt: string }[] }

type Window = { fulfilled: number; missed: number; rate: number | null }
const rate = (w: Window) => w.rate == null ? 'sem dados' : `${w.rate}% (${w.fulfilled} cumpridas, ${w.missed} perdidas)`

export function Home() {
  const me = useOutletContext<Me>()
  const week = useQuery({ queryKey: ['week'], queryFn: () => api<Day[]>('/api/availability') })
  const consistency = useQuery({ queryKey: ['consistency'], queryFn: () => api<{ week: Window; month: Window }>('/api/consistency') })
  const recovery = useQuery({ queryKey: ['recovery'], queryFn: () => api<{ consecutiveDays: number; warning: boolean }>('/api/recovery') })
  const progression = useQuery({ queryKey: ['progression'], queryFn: () => api<Progression>('/api/progression') })
  const short = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone: me.timezone }).format(new Date())
  const weekday = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].indexOf(short) + 1
  const today = week.data?.find(d => d.weekday === weekday)
  const p = progression.data

  return (
    <>
      <h1>{me.name}</h1>
      {progression.isError && <p>Não foi possível carregar sua progressão.</p>}
      {p && <>
        <p className={s.xp}><b>{p.level}</b> Nível, rank {p.rank}</p>
        <progress className={s.bar} aria-label="Progresso no nível" value={p.totalXp - p.levelStartXp} max={p.nextLevelXp - p.levelStartXp} />
        <p className={s.muted}>{p.totalXp} XP. Faltam {p.nextLevelXp - p.totalXp} para o nível {p.level + 1}.</p>
      </>}
      <h2>Consistência</h2>
      {consistency.data && <p>Semana: {rate(consistency.data.week)}. Mês: {rate(consistency.data.month)}.</p>}
      <p className={s.muted}>Conta missões cumpridas e perdidas. Descanso planejado, cancelamentos e dias sem planejamento ficam fora do cálculo.</p>
      {recovery.data?.warning && <p role="status">Você treinou {recovery.data.consecutiveDays} dias seguidos. Considere um dia de descanso.</p>}
      <h2>Hoje</h2>
      <p>{week.isPending ? 'Carregando…' :
        week.isError ? 'Não foi possível carregar sua semana.' :
        today?.kind === 'TRAINING' ? today.activities.map(a => activityNames[a]).join(', ') :
        today?.kind === 'REST' ? 'Descanso planejado.' :
        <>Nada planejado. <Link to="/semana">Montar minha semana</Link></>}</p>
      <h2>Histórico de XP</h2>
      {p && p.history.length === 0 && <p className={s.muted}>Nenhum XP ainda. <Link to="/missoes">Cumprir uma missão</Link></p>}
      <ul>{p?.history.map(h => (
        <li key={h.createdAt + h.reason}>{h.amount > 0 ? '+' : ''}{h.amount} XP, {h.reason}</li>
      ))}</ul>
    </>
  )
}
