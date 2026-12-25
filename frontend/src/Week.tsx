import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { activityNames, api, weekdays, type Day } from './api'
import s from './app.module.css'
import { Skeleton } from './ui'

export function Week() {
  const week = useQuery({ queryKey: ['week'], queryFn: () => api<Day[]>('/api/availability') })
  if (week.isPending) return <Skeleton lines={5} />
  if (week.isError) return <p className={s.state}>Não foi possível carregar sua semana.</p>
  const initial = weekdays.map((_, i) => week.data.find(d => d.weekday === i + 1)
    ?? { weekday: i + 1, kind: 'UNPLANNED' as const, activities: [] })
  return <Editor initial={initial} />
}

function Editor({ initial }: { initial: Day[] }) {
  const [days, setDays] = useState(initial)
  const [message, setMessage] = useState('')
  const [saving, setSaving] = useState(false)
  const client = useQueryClient()
  const change = (next: Day) => { setDays(all => all.map(d => d.weekday === next.weekday ? next : d)); setMessage('') }

  const save = async () => {
    const empty = days.find(d => d.kind === 'TRAINING' && d.activities.length === 0)
    if (empty) return setMessage(`Escolha uma atividade para ${weekdays[empty.weekday - 1]}.`)
    setSaving(true)
    try {
      await api('/api/availability', 'PUT', { days })
      client.setQueryData(['week'], days)
      setMessage('Semana salva.')
    } catch {
      setMessage('Não foi possível salvar. Tente de novo.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <h1>Minha semana</h1>
      {days.map(d => (
        <fieldset key={d.weekday} className={s.day}>
          <legend>{weekdays[d.weekday - 1]}</legend>
          <select aria-label={`Plano de ${weekdays[d.weekday - 1]}`} value={d.kind}
            onChange={e => change({ ...d, kind: e.target.value as Day['kind'], activities: [] })}>
            <option value="UNPLANNED">Sem planejamento</option>
            <option value="TRAINING">Treino</option>
            <option value="REST">Descanso</option>
          </select>
          {d.kind === 'TRAINING' && Object.entries(activityNames).map(([id, name]) => (
            <label key={id}>
              <input type="checkbox" checked={d.activities.includes(id)}
                onChange={e => change({ ...d, activities: e.target.checked ? [...d.activities, id] : d.activities.filter(a => a !== id) })} />
              {name}
            </label>
          ))}
        </fieldset>
      ))}
      <button className={s.primary} onClick={save} disabled={saving}>Salvar semana</button>
      <p role="status">{message}</p>
    </>
  )
}
