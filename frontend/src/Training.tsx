import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { activityNames, api, ApiError } from './api'
import { notify } from './messages'
import s from './app.module.css'
import { Chip, Chips, ErrorRetry, Skeleton } from './ui'

type SetRow = { exercise: string; reps: string; loadKg: string }
type Session = { id: string; modality: string; performedAt: string; durationSeconds: number; distanceMeters: number | null
  paceSecondsPerKm: number | null; judoType: string | null; techniques: string | null; randoriRounds: number | null
  notes: string; xpAwarded: number; voided: boolean; sets: { exercise: string; reps: number | null; loadKg: number | null }[] }
type Mission = { id: string; title: string; category: string; status: string; plannedDate: string; dueDate: string }

type Best = { metric: string; subject: string; value: number }
const metricName: Record<string, string> = { RUN_LONGEST: 'Corrida mais longa', RUN_BEST_PACE: 'Melhor ritmo (3 km ou mais)', MAX_LOAD: 'Carga máxima', MAX_REPS: 'Máximo de repetições sem carga' }
const pace = (sec: number) => { const r = Math.round(sec); return `${Math.floor(r / 60)}:${String(r % 60).padStart(2, '0')}/km` }
const bestText = (b: Best) => b.metric === 'RUN_LONGEST' ? `${(b.value / 1000).toFixed(2)} km` : b.metric === 'RUN_BEST_PACE' ? pace(b.value) : b.metric === 'MAX_LOAD' ? `${b.value} kg` : `${b.value} reps`
const volume = (t: Session) => t.sets.reduce((sum, x) => sum + (x.reps ?? 0) * (x.loadKg ?? 1), 0)
const compare = (t: Session, prev?: Session) => {
  if (!prev) return ''
  if (t.paceSecondsPerKm && prev.paceSecondsPerKm) { const d = t.paceSecondsPerKm - prev.paceSecondsPerKm; return d === 0 ? ' Mesmo ritmo do treino anterior.' : ` Ritmo ${Math.abs(d)} s/km ${d < 0 ? 'mais rápido' : 'mais lento'} que o anterior.` }
  if (t.sets.length && prev.sets.length) { const d = Math.round(volume(t) - volume(prev)); return d === 0 ? ' Mesmo volume do treino anterior.' : ` Volume ${Math.abs(d)} ${d > 0 ? 'acima' : 'abaixo'} do treino anterior.` }
  return ''
}
const localNow = () => { const d = new Date(); d.setMinutes(d.getMinutes() - d.getTimezoneOffset()); return d.toISOString().slice(0, 16) }
const blankSet = (): SetRow => ({ exercise: '', reps: '', loadKg: '' })

export function Training() {
  const history = useQuery({ queryKey: ['training'], queryFn: () => api<Session[]>('/api/training') })
  const missions = useQuery({ queryKey: ['missions'], queryFn: () => api<Mission[]>('/api/missions') })
  const records = useQuery({ queryKey: ['records'], queryFn: () => api<Best[]>('/api/training/records') })
  const client = useQueryClient()
  const [modality, setModality] = useState('RUNNING')
  const [when, setWhen] = useState(localNow())
  const [minutes, setMinutes] = useState('')
  const [km, setKm] = useState('')
  const [notes, setNotes] = useState('')
  const [missionId, setMissionId] = useState('')
  const [sets, setSets] = useState<SetRow[]>([blankSet()])
  const [judoType, setJudoType] = useState('AULA')
  const [techniques, setTechniques] = useState('')
  const [rounds, setRounds] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [showForm, setShowForm] = useState(false)
  const [newRecord, setNewRecord] = useState(false)

  const strength = modality === 'STRENGTH' || modality === 'CALISTHENICS'
  const options = missions.data?.filter(m => (m.status === 'PENDING' || m.status === 'IN_PROGRESS')
    && (m.category === modality || m.category === 'CUSTOM')) ?? []

  const refresh = () => Promise.all(['training', 'records', 'missions', 'progression', 'me', 'consistency', 'recovery', 'challenges', 'analytics', 'achievements'].map(k => client.invalidateQueries({ queryKey: [k] })))

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    const duration = Math.round(Number(minutes) * 60)
    if (!duration || duration < 300) return setMessage('Informe a duração (mínimo de 5 minutos).')
    setBusy(true); setMessage('')
    try {
      const r = await api<{ xp: number; records: unknown[] }>('/api/training', 'POST', {
        modality, performedAt: new Date(when).toISOString(), durationSeconds: duration, notes, missionId: missionId || null,
        distanceMeters: modality === 'RUNNING' ? Math.round(Number(km) * 1000) : null,
        sets: strength ? sets.filter(x => x.exercise.trim()).map(x => ({ exercise: x.exercise, reps: x.reps ? Number(x.reps) : null, loadKg: x.loadKg ? Number(x.loadKg) : null })) : null,
        judo: modality === 'JUDO' ? { type: judoType, techniques, randoriRounds: rounds ? Number(rounds) : null } : null,
      })
      setMessage(`Treino registrado. +${r.xp} XP.`)
      window.dispatchEvent(new CustomEvent('ironlog:xp', { detail: r.xp }))
      if (r.records.length) { notify('NEW_RECORD'); setNewRecord(true) }
      setShowForm(false); setMinutes(''); setKm(''); setNotes(''); setMissionId(''); setSets([blankSet()]); setTechniques(''); setRounds('')
    } catch (err) {
      setMessage(err instanceof ApiError && err.status === 409 ? 'Essa missão não pode ser vinculada a este treino.'
        : 'Confira os dados: duração, distância, ritmo e séries precisam ser realistas.')
    } finally {
      await refresh(); setBusy(false)
    }
  }

  const voidSession = async (id: string) => {
    if (!confirm('Corrigir este treino? O XP dele será estornado.')) return
    setBusy(true)
    try { await api(`/api/training/${id}/void`, 'POST'); setMessage('Treino corrigido. XP estornado.') }
    catch { setMessage('Não foi possível corrigir o treino.') }
    finally { await refresh(); setBusy(false) }
  }
  const setRow = (i: number, patch: Partial<SetRow>) => setSets(all => all.map((r, j) => j === i ? { ...r, ...patch } : r))

  return (
    <>
      <div className={s.toolbar}><h1>Treinos</h1>
        <button type="button" className={s.primary} aria-expanded={showForm} onClick={() => setShowForm(v => !v)}>{showForm ? 'Fechar' : '+ Registrar treino'}</button></div>
      {newRecord && <p><span className={s.stamp}>Recorde</span></p>}
      {!!records.data?.length && <section><div className={s.recordsHead}><h2>Recordes</h2><span className={s.stamp}>Recorde</span></div>{records.data.map(b => <div key={b.metric + b.subject}>{metricName[b.metric]}{b.metric.startsWith('MAX') && `, ${b.subject}`}: <b>{bestText(b)}</b></div>)}</section>}
      <h2 className={s.sectionTitle}>Histórico</h2>
      <p role="status">{message}</p>
      {history.isPending && <Skeleton lines={4} label="Carregando treinos" />}
      {history.isError && <ErrorRetry text="Não foi possível carregar o histórico." onRetry={() => history.refetch()} />}
      {history.data?.length === 0 && <p className={s.muted}>Nenhum treino registrado.</p>}
      {history.data?.map((t, i) => (
        <article key={t.id} className={`${s.day} ${t.voided ? s.dimmed : ''}`}>
          <div className={s.grow}>
            <b>{activityNames[t.modality]}</b>{t.voided && ' (corrigido)'}
            <Chips>
              <Chip tone="dim">{new Date(t.performedAt).toLocaleString('pt-BR')}</Chip>
              <Chip>{Math.round(t.durationSeconds / 60)} min</Chip>
              {t.distanceMeters != null && <Chip>{(t.distanceMeters / 1000).toFixed(2)} km · {pace(t.paceSecondsPerKm!)}</Chip>}
              {!t.voided && <Chip tone="steel">+{t.xpAwarded} XP</Chip>}
              {t.voided && <Chip tone="dim">XP estornado</Chip>}
            </Chips>
            {!t.voided && compare(t, history.data!.slice(i + 1).find(x => !x.voided && x.modality === t.modality)) && <div className={s.muted}>{compare(t, history.data!.slice(i + 1).find(x => !x.voided && x.modality === t.modality)).trim()}</div>}
            {t.sets.map((x, i) => <div key={i}>{x.exercise}{x.reps && `, ${x.reps} reps`}{x.loadKg != null && `, ${x.loadKg} kg`}</div>)}
            {t.judoType && <div>{t.judoType}{t.techniques && `, ${t.techniques}`}{t.randoriRounds != null && `, ${t.randoriRounds} rodadas`}</div>}
            {t.notes && <div>{t.notes}</div>}
          </div>
          {!t.voided && <button className={s.quiet} disabled={busy} onClick={() => voidSession(t.id)}>Corrigir</button>}
        </article>
      ))}
      {showForm && <div className={s.createPanel}>
      <form className={s.panel} onSubmit={submit}>
        <label>Modalidade<select value={modality} onChange={e => { setModality(e.target.value); setMissionId('') }}>
          {Object.entries(activityNames).map(([v, n]) => <option key={v} value={v}>{n}</option>)}</select></label>
        <label>Quando<input type="datetime-local" value={when} max={localNow()} onChange={e => setWhen(e.target.value)} required /></label>
        <label>Duração (minutos)<input type="number" inputMode="numeric" min="5" max="360" value={minutes} onChange={e => setMinutes(e.target.value)} required /></label>
        {modality === 'RUNNING' && <label>Distância (km)<input type="number" inputMode="decimal" step="0.01" min="0.1" max="100" value={km} onChange={e => setKm(e.target.value)} required /></label>}
        {strength && <>
          {sets.map((r, i) => (
            <fieldset key={i} className={s.day}>
              <legend>Série {i + 1}</legend>
              <input aria-label="Exercício" placeholder="Exercício" maxLength={80} value={r.exercise} onChange={e => setRow(i, { exercise: e.target.value })} />
              <input aria-label="Repetições" type="number" inputMode="numeric" min="1" placeholder="Reps" value={r.reps} onChange={e => setRow(i, { reps: e.target.value })} />
              <input aria-label="Carga em kg" type="number" inputMode="decimal" min="0" step="0.5" placeholder="Carga (kg)" value={r.loadKg} onChange={e => setRow(i, { loadKg: e.target.value })} />
            </fieldset>))}
          <button type="button" className={s.quiet} onClick={() => setSets(a => [...a, blankSet()])}>Adicionar série</button>
        </>}
        {modality === 'JUDO' && <>
          <label>Tipo<select value={judoType} onChange={e => setJudoType(e.target.value)}>
            <option value="AULA">Aula</option><option value="TECNICA">Técnica</option><option value="RANDORI">Randori</option></select></label>
          <label>Técnicas trabalhadas<input maxLength={300} value={techniques} onChange={e => setTechniques(e.target.value)} /></label>
          <label>Rodadas de randori<input type="number" inputMode="numeric" min="0" max="100" value={rounds} onChange={e => setRounds(e.target.value)} /></label>
        </>}
        <label>Observações<input maxLength={500} value={notes} onChange={e => setNotes(e.target.value)} /></label>
        {options.length > 0 && <label>Cumpre a missão<select value={missionId} onChange={e => setMissionId(e.target.value)}>
          <option value="">Nenhuma (treino avulso)</option>{options.map(m => <option key={m.id} value={m.id}>{m.title}</option>)}</select></label>}
        <button className={s.primary} disabled={busy}>Registrar treino</button>
      </form>
      </div>}
    </>
  )
}
