import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from './api'
import { BarChart, LineChart, type P } from './Charts'
import { br, pace } from './format'
import s from './app.module.css'
import { Skeleton } from './ui'

type Analytics = { xpByDay: P[]; sessionsByWeek: P[]; consistencyByWeek: P[]; runDistanceKm: P[]; runPace: P[]
  loadByExercise: Record<string, P[]>; missions: { fulfilled: number; missed: number; cancelled: number; rate: number | null }
  completedChallenges: { name: string; difficulty: string; xpReward: number; completedAt: string }[] }

export function Progress() {
  const q = useQuery({ queryKey: ['analytics'], queryFn: () => api<Analytics>('/api/analytics') })
  const [exercise, setExercise] = useState('')
  if (q.isPending) return <Skeleton lines={5} />
  if (q.isError) return <p className={s.state}>Não foi possível carregar seus dados.</p>
  const a = q.data
  const names = Object.keys(a.loadByExercise)
  const current = names.includes(exercise) ? exercise : names[0]
  const total = a.missions.fulfilled + a.missions.missed

  return (
    <>
      <h1>Progresso</h1>
      <p className={s.muted}>Todos os gráficos vêm dos seus registros. Onde não há dado, o gráfico fica vazio.</p>
      <div className={s.cols}>
        <section className={s.card}><h2>XP por dia, 30 dias</h2><BarChart data={a.xpByDay} label="XP adquirido por dia nos últimos 30 dias" format={n => `${n} XP`} /></section>
        <section className={s.card}><h2>Treinos por semana, 12 semanas</h2><BarChart data={a.sessionsByWeek} label="Treinos registrados por semana" format={n => `${n}`} /></section>
        <section className={s.card}><h2>Consistência por semana</h2><LineChart data={a.consistencyByWeek} label="Consistência semanal, em porcentagem" format={n => `${n}%`} /></section>
        <section className={s.card}><h2>Missões, 30 dias</h2>
          <p><b className={s.big}>{a.missions.rate == null ? 'sem dados' : `${a.missions.rate}%`}</b></p>
          <p className={s.muted}>{total === 0 ? 'Nenhuma missão cumprida ou perdida no período.' : `${a.missions.fulfilled} cumpridas, ${a.missions.missed} perdidas, ${a.missions.cancelled} canceladas (fora do cálculo).`}</p></section>
        <section className={s.card}><h2>Distância por corrida</h2><LineChart data={a.runDistanceKm} label="Distância de cada corrida, em quilômetros" format={n => `${n.toFixed(1)} km`} /></section>
        <section className={s.card}><h2>Ritmo das corridas</h2><LineChart data={a.runPace} label="Ritmo de cada corrida, em minutos por quilômetro" format={pace} />
          <p className={s.muted}>Corridas de 1 km ou mais. Menor é melhor.</p></section>
        <section className={s.card}><h2>Evolução da carga</h2>
          {names.length === 0 ? <p className={s.muted}>Sem dados ainda.</p> : <>
            <select aria-label="Exercício" value={current} onChange={e => setExercise(e.target.value)}>{names.map(n => <option key={n}>{n}</option>)}</select>
            <LineChart data={a.loadByExercise[current]} label={`Carga máxima por treino em ${current}`} format={n => `${n} kg`} /></>}</section>
        <section className={s.card}><h2>Desafios concluídos</h2>
          {a.completedChallenges.length === 0 ? <p className={s.muted}>Nenhum desafio concluído ainda.</p>
            : <ul>{a.completedChallenges.map(c => <li key={c.name + c.completedAt}>{c.name}, {c.difficulty}, +{c.xpReward} XP, {br(c.completedAt.slice(0, 10))}</li>)}</ul>}</section>
      </div>
    </>
  )
}
