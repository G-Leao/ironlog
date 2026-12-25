import { useQuery } from '@tanstack/react-query'
import { Link, useOutletContext } from 'react-router'
import { activityNames, api, type Day, type Me } from './api'
import { bestText, metricName, pace, type Best } from './format'
import s from './app.module.css'
import { Chip, Chips, ErrorRetry, Skeleton, XpBar } from './ui'

type Progression = { totalXp: number; level: number; rank: string; levelStartXp: number; nextLevelXp: number }
type Window = { fulfilled: number; missed: number; rate: number | null }
type Mission = { id: string; title: string; status: string; plannedDate: string }
type Challenge = { id: string; name: string; status: string; progress: number; target: number }
type Session = { id: string; modality: string; performedAt: string; durationSeconds: number; distanceMeters: number | null; paceSecondsPerKm: number | null; xpAwarded: number; voided: boolean }
type Analytics = { week: { sessions: number; xp: number; runMeters: number } }
const rate = (w: Window) => w.rate == null ? 'sem dados' : `${w.rate}% (${w.fulfilled} cumpridas, ${w.missed} perdidas)`

export function Home() {
  const me = useOutletContext<Me>()
  const get = <T,>(key: string, path: string) => useQuery({ queryKey: [key], queryFn: () => api<T>(path) })
  const week = get<Day[]>('week', '/api/availability')
  const progression = get<Progression>('progression', '/api/progression')
  const consistency = get<{ week: Window; month: Window }>('consistency', '/api/consistency')
  const recovery = get<{ consecutiveDays: number; warning: boolean }>('recovery', '/api/recovery')
  const missions = get<Mission[]>('missions', '/api/missions')
  const challenges = get<Challenge[]>('challenges', '/api/challenges')
  const training = get<Session[]>('training', '/api/training')
  const records = get<Best[]>('records', '/api/training/records')
  const analytics = get<Analytics>('analytics', '/api/analytics')

  const today = new Intl.DateTimeFormat('en-CA', { timeZone: me.timezone }).format(new Date())
  const short = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone: me.timezone }).format(new Date())
  const plan = week.data?.find(d => d.weekday === ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].indexOf(short) + 1)
  const p = progression.data
  const due = missions.data?.filter(m => (m.status === 'PENDING' || m.status === 'IN_PROGRESS') && m.plannedDate <= today).slice(0, 5)
  const active = challenges.data?.filter(c => c.status === 'ACTIVE').slice(0, 3)
  const recent = training.data?.filter(t => !t.voided).slice(0, 5)

  return (
    <>
      <h1>{me.name}</h1>
      {recovery.data?.warning && <p role="status">Você treinou {recovery.data.consecutiveDays} dias seguidos. Considere um dia de descanso.</p>}
      <section className={s.hero} data-rank={p?.rank} aria-label="Nível e patente">
        {p ? <>
          <div className={s.heroTop}><span className={s.heroLevel}>{p.level}</span><span className={s.heroRank}>{p.rank}</span></div>
          <XpBar label="Progresso no nível" value={p.totalXp - p.levelStartXp} max={p.nextLevelXp - p.levelStartXp} />
          <div className={s.heroMeta}>
            <span><b>{p.totalXp} XP</b> no total</span>
            <span>Faltam <b>{p.nextLevelXp - p.totalXp} XP</b> para o nível {p.level + 1}</span>
          </div>
        </> : progression.isError
          ? <ErrorRetry text="Não foi possível carregar seu nível." onRetry={() => progression.refetch()} />
          : <Skeleton lines={3} label="Carregando nível" />}
      </section>
      <div className={s.cols}>
        <section className={`${s.card} ${s.todayCard}`}>
          <h2>Hoje</h2>
          <p>{plan?.kind === 'TRAINING' ? `Treino: ${plan.activities.map(a => activityNames[a]).join(', ')}.` : plan?.kind === 'REST' ? 'Descanso planejado.' : <>Nada planejado. <Link to="/semana">Montar minha semana</Link></>}</p>
          {due?.length ? <ul>{due.map(m => <li key={m.id}><Link to="/missoes">{m.title}</Link></li>)}</ul> : <p className={s.muted}>Nenhuma missão pendente para hoje.</p>}
        </section>
        <section className={s.card}>
          <h2>Desafios ativos</h2>
          {active?.length ? active.map(c => <div key={c.id}><Link to="/desafios">{c.name}</Link>
            <XpBar label={`Progresso de ${c.name}`} value={Math.min(c.progress, c.target)} max={c.target} /></div>)
            : <p className={s.muted}>Nenhum desafio ativo. <Link to="/desafios">Ver sugestões</Link></p>}
        </section>
        <section className={s.card}>
          <h2>Consistência</h2>
          {consistency.data && <p>Semana: {rate(consistency.data.week)}.<br />Mês: {rate(consistency.data.month)}.</p>}
          <p className={s.muted}>Descanso planejado, cancelamentos e dias sem planejamento ficam fora do cálculo.</p>
        </section>
        <section className={s.card}>
          <h2>Últimos 7 dias</h2>
          {analytics.data ? <Chips><Chip>{analytics.data.week.sessions} treino(s)</Chip><Chip tone="steel">+{analytics.data.week.xp} XP</Chip><Chip>{(analytics.data.week.runMeters / 1000).toFixed(1)} km corridos</Chip></Chips>
            : analytics.isError ? <ErrorRetry text="Não foi possível carregar." onRetry={() => analytics.refetch()} /> : <Skeleton lines={2} />}
        </section>
        <section className={s.card}>
          <h2>Atividades recentes</h2>
          {recent?.length ? <ul>{recent.map(t => <li key={t.id}>{activityNames[t.modality]}, {new Date(t.performedAt).toLocaleDateString('pt-BR')}, {Math.round(t.durationSeconds / 60)} min
            {t.distanceMeters && `, ${(t.distanceMeters / 1000).toFixed(1)} km, ${pace(t.paceSecondsPerKm!)}`}, +{t.xpAwarded} XP</li>)}</ul>
            : <p className={s.muted}>Nenhum treino registrado. <Link to="/treinos">Registrar treino</Link></p>}
        </section>
        <section className={s.card}>
          <div className={s.recordsHead}><h2>Recordes atuais</h2>{!!records.data?.length && <span className={s.stamp}>Recorde</span>}</div>
          {records.data?.length ? <ul>{records.data.slice(0, 4).map(b => <li key={b.metric + b.subject}>{metricName[b.metric]}{b.metric.startsWith('MAX') && `, ${b.subject}`}: <b>{bestText(b)}</b></li>)}</ul>
            : <p className={s.muted}>Os recordes aparecem conforme você registra treinos.</p>}
        </section>
      </div>
    </>
  )
}
