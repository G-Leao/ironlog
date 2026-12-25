import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useOutletContext } from 'react-router'
import { activityNames, api, ApiError, type Me } from './api'
import { notify } from './messages'
import s from './app.module.css'
import { Chip, Chips, difficultyNames as difficulties, ErrorRetry, Skeleton, XpBar } from './ui'

type Challenge = { id: string; name: string; description: string; metric: string; subject: string | null; target: number
  unit: string; startsAt: string; endsAt: string; difficulty: string; requestedDifficulty: string; xpReward: number; status: string; progress: number }
const statuses: Record<string, string> = { ACTIVE: 'Ativo', COMPLETED: 'Concluído', FAILED: 'Não concluído', CANCELLED: 'Cancelado' }
const br = (d: string) => d.split('-').reverse().join('/')
const amount = (c: Challenge, v: number) => c.metric === 'RUN_DISTANCE' ? `${(v / 1000).toFixed(1)} km` : c.metric === 'CONSISTENCY' ? `${v}%` : c.metric === 'PR_BEAT' ? (v ? 'recorde batido' : 'recorde não batido') : `${v} ${c.unit}`
type Suggestion = { kind: string; name: string; reason: string; target: number; startsAt: string; endsAt: string; difficulty: string }

function ChallengeSuggestions() {
  const list = useQuery({ queryKey: ['challenge-suggestions'], queryFn: () => api<Suggestion[]>('/api/challenges/suggestions') })
  const client = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')
  const act = async (x: Suggestion, action: 'accept' | 'dismiss') => {
    setBusy(true); setMessage('')
    try { await api(`/api/challenges/suggestions/${x.kind}/${action}`, 'POST') }
    catch { setMessage('Não foi possível concluir. A sugestão pode já ter sido tratada.') }
    finally { await Promise.all(['challenge-suggestions', 'challenges'].map(k => client.invalidateQueries({ queryKey: [k] }))); setBusy(false) }
  }
  if (!list.data?.length) return null
  return (
    <section>
      <h2>Sugestões do sistema</h2>
      {list.data.map(x => (
        <article key={x.kind} className={s.day}>
          <div className={s.grow}><b>{x.name}</b><div className={s.muted}>{x.reason}</div>
            <Chips><Chip>{difficulties[x.difficulty]}</Chip><Chip tone="dim">{br(x.startsAt)} a {br(x.endsAt)}</Chip></Chips></div>
          <button className={s.primary} disabled={busy} onClick={() => act(x, 'accept')}>Aceitar</button>
          <button className={s.quiet} disabled={busy} onClick={() => act(x, 'dismiss')}>Recusar</button>
        </article>
      ))}
      <p role="status">{message}</p>
    </section>
  )
}

export function Challenges() {
  const me = useOutletContext<Me>()
  const today = new Intl.DateTimeFormat('en-CA', { timeZone: me.timezone }).format(new Date())
  const list = useQuery({ queryKey: ['challenges'], queryFn: () => api<Challenge[]>('/api/challenges') })
  const client = useQueryClient()
  const [name, setName] = useState('')
  const [metric, setMetric] = useState('RUN_DISTANCE')
  const [subject, setSubject] = useState('')
  const [target, setTarget] = useState('')
  const [startsAt, setStartsAt] = useState(today)
  const [endsAt, setEndsAt] = useState(today)
  const [difficulty, setDifficulty] = useState('MODERATE')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [showForm, setShowForm] = useState(false)

  const refresh = () => Promise.all(['challenges', 'challenge-suggestions'].map(k => client.invalidateQueries({ queryKey: [k] })))
  const create = async (e: FormEvent) => {
    e.preventDefault()
    const value = Number(target.replace(',', '.'))
    if (!name.trim() || (metric !== 'PR_BEAT' && !(value > 0))) return setMessage('Informe o nome e uma meta válida.')
    setBusy(true); setMessage('')
    try {
      await api('/api/challenges', 'POST', { name, metric, subject: subject || null, startsAt, endsAt, difficulty,
        target: metric === 'PR_BEAT' ? 1 : Math.round(metric === 'RUN_DISTANCE' ? value * 1000 : value) })
      setMessage('Desafio criado.')
      notify('CHALLENGE_STARTED')
      setName(''); setTarget(''); setSubject(''); setShowForm(false)
    } catch { setMessage('Confira os dados: datas (até 90 dias, sem passado), meta e exercício.') }
    finally { await refresh(); setBusy(false) }
  }
  const cancel = async (id: string) => {
    setBusy(true)
    try { await api(`/api/challenges/${id}/cancel`, 'POST') } catch (e) { setMessage(e instanceof ApiError && e.status === 409 ? 'Só desafios ativos podem ser cancelados.' : 'Não foi possível cancelar.') }
    finally { await refresh(); setBusy(false) }
  }

  return (
    <>
      <div className={s.toolbar}><h1>Desafios</h1>
        <button type="button" className={s.primary} aria-expanded={showForm} onClick={() => setShowForm(v => !v)}>{showForm ? 'Fechar' : '+ Novo desafio'}</button></div>
      <ChallengeSuggestions />
      <p className={s.muted}>A recompensa vale o menor entre a dificuldade pedida, o tamanho da meta e o teto do seu histórico. O progresso vem só dos treinos registrados.</p>
      <p role="status">{message}</p>
      {list.isPending && <Skeleton lines={4} label="Carregando desafios" />}
      {list.isError && <ErrorRetry text="Não foi possível carregar os desafios." onRetry={() => list.refetch()} />}
      {list.data?.length === 0 && <p className={s.muted}>Nenhum desafio ainda.</p>}
      {list.data?.map(c => (
        <article key={c.id} className={s.day}>
          <div className={s.grow}>
            <b>{c.name}</b>
            <Chips>
              <Chip tone={c.status === 'ACTIVE' ? undefined : c.status === 'COMPLETED' ? 'steel' : 'dim'}>{statuses[c.status]}</Chip>
              <Chip>{difficulties[c.difficulty]}{c.requestedDifficulty !== c.difficulty && ` (pediu ${difficulties[c.requestedDifficulty]})`}</Chip>
              <Chip tone="steel">{c.xpReward} XP</Chip>
              <Chip tone="dim">{br(c.startsAt)} a {br(c.endsAt)}</Chip>
            </Chips>
            <XpBar label={`Progresso de ${c.name}`} value={Math.min(c.progress, c.target)} max={c.target} />
            <div>{amount(c, c.progress)} de {amount(c, c.target)}{c.subject && `, ${activityNames[c.subject] ?? c.subject}`}</div>
          </div>
          {c.status === 'ACTIVE' && <button className={s.quiet} disabled={busy} onClick={() => cancel(c.id)}>Cancelar</button>}
        </article>
      ))}
      {showForm && <div className={s.createPanel}>
      <form className={s.panel} onSubmit={create}>
        <label>Nome<input maxLength={100} value={name} onChange={e => setName(e.target.value)} /></label>
        <label>O que conta<select value={metric} onChange={e => { setMetric(e.target.value); setSubject(e.target.value === 'PR_BEAT' ? 'RUN_BEST_PACE' : '') }}>
          <option value="RUN_DISTANCE">Distância de corrida (km)</option>
          <option value="SESSIONS">Quantidade de treinos</option>
          <option value="EXERCISE_REPS">Repetições de um exercício</option>
          <option value="CONSISTENCY">Consistência mínima (%)</option>
          <option value="PR_BEAT">Melhorar um recorde</option></select></label>
        {metric === 'PR_BEAT' && <label>Recorde<select value={subject} onChange={e => setSubject(e.target.value)}>
          <option value="RUN_BEST_PACE">Melhor ritmo (3 km ou mais)</option><option value="RUN_LONGEST">Corrida mais longa</option></select></label>}
        {metric === 'SESSIONS' && <label>Modalidade (opcional)<select value={subject} onChange={e => setSubject(e.target.value)}>
          <option value="">Qualquer</option>{Object.entries(activityNames).map(([v, n]) => <option key={v} value={v}>{n}</option>)}</select></label>}
        {metric === 'EXERCISE_REPS' && <label>Exercício<input maxLength={80} placeholder="Ex.: barra fixa" value={subject} onChange={e => setSubject(e.target.value)} /></label>}
        {metric !== 'PR_BEAT' && <label>Meta{metric === 'CONSISTENCY' && ' (%, mínimo de 14 dias e 8 compromissos)'}<input type="number" step="any" min="0" value={target} onChange={e => setTarget(e.target.value)} /></label>}
        <label>Início<input type="date" min={today} value={startsAt} onChange={e => setStartsAt(e.target.value)} /></label>
        <label>Fim<input type="date" min={startsAt} value={endsAt} onChange={e => setEndsAt(e.target.value)} /></label>
        <label>Dificuldade desejada<select value={difficulty} onChange={e => setDifficulty(e.target.value)}>
          {Object.entries(difficulties).map(([v, n]) => <option key={v} value={v}>{n}</option>)}</select></label>
        <button className={s.primary} disabled={busy}>Criar desafio</button>
      </form>
      </div>}
    </>
  )
}
