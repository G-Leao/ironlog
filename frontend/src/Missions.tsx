import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useOutletContext } from 'react-router'
import { activityNames, api, ApiError, type Me } from './api'
import { notify } from './messages'
import s from './app.module.css'
import { Suggestions } from './Suggestions'
import { Chip, Chips, difficultyNames as difficulties, ErrorRetry, Skeleton } from './ui'

type Mission = { id: string; title: string; description: string; category: string; difficulty: string
  plannedDate: string; dueDate: string; status: string; xpAwarded: number }
type Change = { change: string; oldValue: string | null; newValue: string; at: string }
const categories: Record<string, string> = { ...activityNames, PERSONAL: 'Objetivo pessoal', REST: 'Descanso' }
const statuses: Record<string, string> = { PENDING: 'Pendente', IN_PROGRESS: 'Em andamento', COMPLETED: 'Concluída', MISSED: 'Perdida', CANCELLED: 'Cancelada' }
const br = (d: string) => d.split('-').reverse().join('/')

export function Missions() {
  const me = useOutletContext<Me>()
  const today = new Intl.DateTimeFormat('en-CA', { timeZone: me.timezone }).format(new Date())
  const blank = { title: '', description: '', category: 'CUSTOM', difficulty: 'MODERATE', plannedDate: today, dueDate: today }
  const list = useQuery({ queryKey: ['missions'], queryFn: () => api<Mission[]>('/api/missions') })
  const client = useQueryClient()
  const [form, setForm] = useState(blank)
  const [editing, setEditing] = useState<string | null>(null)
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [showForm, setShowForm] = useState(false)
  const [completing, setCompleting] = useState<string | null>(null)
  const [history, setHistory] = useState<{ id: string; items: Change[] } | null>(null)

  const run = async (task: () => Promise<string>) => {
    setBusy(true); setMessage(''); setHistory(null)
    try {
      setMessage(await task())
    } catch (e) {
      setMessage(e instanceof ApiError && e.status === 409 ? 'Essa ação não é permitida para a missão.' : 'Não foi possível concluir. Confira os dados.')
    } finally {
      await Promise.all(['missions', 'progression', 'me', 'consistency', 'challenges', 'analytics', 'achievements'].map(k => client.invalidateQueries({ queryKey: [k] })))
      setBusy(false)
    }
  }
  const reset = () => { setForm(blank); setEditing(null) }
  const save = (e: FormEvent) => {
    e.preventDefault()
    if (!form.title.trim()) return setMessage('Dê um título à missão.')
    run(async () => {
      await api(editing ? `/api/missions/${editing}` : '/api/missions', editing ? 'PUT' : 'POST', form)
      reset(); setShowForm(false)
      return 'Missão salva.'
    })
  }
  const act = (m: Mission, action: string) => run(async () => {
    const r = await api<{ xp: number } | undefined>(`/api/missions/${m.id}/${action}`, 'POST')
    if (action === 'complete') { notify('MISSION_COMPLETED'); window.dispatchEvent(new CustomEvent('ironlog:xp', { detail: r?.xp ?? 0 })) }
    return action === 'complete' ? `+${r?.xp ?? 0} XP.` : 'Missão atualizada.'
  })
  const field = (key: keyof typeof blank) => ({ value: form[key], onChange: (e: { target: { value: string } }) => setForm({ ...form, [key]: e.target.value }) })

  return (
    <>
      <div className={s.toolbar}><h1>Missões</h1>
        <button type="button" className={s.primary} aria-expanded={showForm} onClick={() => { setShowForm(v => !v); if (showForm) reset() }}>{showForm ? 'Fechar' : '+ Nova missão'}</button></div>
      <Suggestions />
      <p className={s.muted}>Concluída sem registro de treino, a missão vale no máximo 60 XP, uma vez por dia. Descanso vale 10 XP se planejado na véspera ou antes.</p>
      <p role="status">{message}</p>
      {list.isPending && <Skeleton lines={4} label="Carregando missões" />}
      {list.isError && <ErrorRetry text="Não foi possível carregar as missões." onRetry={() => list.refetch()} />}
      {list.data?.length === 0 && <p className={s.muted}>Nenhuma missão ainda.</p>}
      {list.data?.map(m => {
        const open = m.status === 'PENDING' || m.status === 'IN_PROGRESS'
        return (
          <article key={m.id} className={`${s.day} ${completing === m.id ? s.doneAnim : ''}`}>
            <div className={s.grow}>
              <b>{m.title}</b>
              <Chips>
                <Chip tone={m.status === 'COMPLETED' ? 'steel' : m.status === 'PENDING' || m.status === 'IN_PROGRESS' ? undefined : 'dim'}>{statuses[m.status]}</Chip>
                <Chip>{difficulties[m.difficulty]}</Chip>
                <Chip tone="dim">{categories[m.category]}</Chip>
                <Chip tone="dim">{br(m.plannedDate)}</Chip>
                {m.status === 'COMPLETED' && <Chip tone="steel">+{m.xpAwarded} XP</Chip>}
              </Chips>
              {m.description && <div>{m.description}</div>}
            </div>
            {open && m.plannedDate <= today && <button className={s.primary} disabled={busy} onClick={() => { setCompleting(m.id); act(m, 'complete') }}>Concluir</button>}
            {m.status === 'PENDING' && m.plannedDate <= today && <button className={s.quiet} disabled={busy} onClick={() => act(m, 'start')}>Iniciar</button>}
            {open && <button className={s.quiet} onClick={() => { setShowForm(true); setEditing(m.id); setForm({ title: m.title, description: m.description, category: m.category, difficulty: m.difficulty, plannedDate: m.plannedDate, dueDate: m.dueDate }); window.scrollTo(0, 0) }}>Editar</button>}
            {open && today <= m.plannedDate && <button className={s.quiet} disabled={busy} onClick={() => act(m, 'cancel')}>Cancelar</button>}
            <button className={s.quiet} onClick={async () => {
              try { setHistory({ id: m.id, items: await api<Change[]>(`/api/missions/${m.id}/history`) }) }
              catch { setMessage('Não foi possível carregar o histórico.') }
            }}>Histórico</button>
            {history?.id === m.id && <ul className={s.full}>{history.items.map((h, i) =>
              <li key={i}>{new Date(h.at).toLocaleString('pt-BR')}: {h.change} {h.oldValue && `${h.oldValue} → `}{h.newValue}</li>)}</ul>}
          </article>
        )
      })}
      {showForm && <div className={s.createPanel}>
      <form className={s.panel} onSubmit={save}>
        <label>Título<input maxLength={100} {...field('title')} /></label>
        <label>Descrição<input maxLength={500} {...field('description')} /></label>
        <label>Categoria<select {...field('category')}>{Object.entries(categories).map(([v, n]) => <option key={v} value={v}>{n}</option>)}</select></label>
        <label>Dificuldade<select {...field('difficulty')}>{Object.entries(difficulties).map(([v, n]) => <option key={v} value={v}>{n}</option>)}</select></label>
        <label>Data planejada<input type="date" min={today} required {...field('plannedDate')} /></label>
        <label>Prazo<input type="date" min={form.plannedDate} required {...field('dueDate')} /></label>
        <button className={s.primary} disabled={busy}>{editing ? 'Salvar alterações' : 'Criar missão'}</button>
        {editing && <button type="button" className={s.quiet} onClick={reset}>Descartar edição</button>}
      </form>
      </div>}
    </>
  )
}
