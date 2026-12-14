import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from './api'
import s from './app.module.css'

type Suggestion = { date: string; category: string; title: string; reason: string }

export function Suggestions() {
  const list = useQuery({ queryKey: ['suggestions'], queryFn: () => api<Suggestion[]>('/api/suggestions') })
  const client = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')

  const act = async (x: Suggestion, action: 'accept' | 'dismiss') => {
    setBusy(true); setMessage('')
    try { await api(`/api/suggestions/${x.date}/${x.category}/${action}`, 'POST') }
    catch { setMessage('Não foi possível concluir. A sugestão pode já ter sido tratada.') }
    finally {
      await Promise.all(['suggestions', 'missions'].map(k => client.invalidateQueries({ queryKey: [k] })))
      setBusy(false)
    }
  }

  if (list.isError) return <p>Não foi possível carregar as sugestões.</p>
  return (
    <section>
      {!!list.data?.length && <h2>Sugestões do sistema</h2>}
      {list.data?.map(x => (
        <article key={x.date + x.category} className={s.day}>
          <div className={s.grow}><b>{x.title}</b><div className={s.muted}>{x.reason}</div></div>
          <button className={s.primary} disabled={busy} onClick={() => act(x, 'accept')}>Aceitar</button>
          <button className={s.quiet} disabled={busy} onClick={() => act(x, 'dismiss')}>Recusar</button>
        </article>
      ))}
      <p role="status">{message}</p>
    </section>
  )
}
