import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from './api'
import s from './app.module.css'

type Test = { code: string; attribute: string; label: string; unit: string; lowerIsBetter: boolean }
type Result = { test: Test; entries: { id: string; value: number; assessedAt: string }[]; first: number | null; latest: number | null; change: number | null }
const attributes: Record<string, string> = { STRENGTH: 'Força', ENDURANCE: 'Resistência', SPEED: 'Velocidade', MOBILITY: 'Mobilidade' }
const clock = (sec: number) => { const r = Math.round(sec); return `${Math.floor(r / 60)}:${String(r % 60).padStart(2, '0')}` }
const show = (t: Test, v: number) => t.unit === 's' ? clock(v) : `${v} ${t.unit}`
const parse = (t: Test, text: string) => {
  if (t.unit !== 's') return Number(text.replace(',', '.'))
  const m = text.match(/^(\d+):([0-5]\d)$/)
  return m ? Number(m[1]) * 60 + Number(m[2]) : NaN
}

export function Indicators() {
  const list = useQuery({ queryKey: ['assessments'], queryFn: () => api<Result[]>('/api/assessments') })
  const client = useQueryClient()
  const [values, setValues] = useState<Record<string, string>>({})
  const [message, setMessage] = useState('')

  const add = async (t: Test) => {
    const value = parse(t, values[t.code] ?? '')
    if (!Number.isFinite(value)) return setMessage(t.unit === 's' ? 'Use o formato mm:ss, por exemplo 24:30.' : 'Informe um número válido.')
    const today = new Intl.DateTimeFormat('en-CA').format(new Date())
    try {
      await api('/api/assessments', 'POST', { testCode: t.code, value, assessedAt: today })
      setValues(v => ({ ...v, [t.code]: '' })); setMessage('Avaliação registrada.')
      await Promise.all(['assessments', 'achievements'].map(k => client.invalidateQueries({ queryKey: [k] })))
    } catch { setMessage('Valor fora do intervalo plausível para este teste.') }
  }

  return (
    <section>
      <h2>Indicadores físicos</h2>
      <p className={s.muted}>Cada indicador vem de uma avaliação sua, nunca de XP. Consistência é calculada pelo histórico, em breve.</p>
      {list.isError && <p>Não foi possível carregar os indicadores.</p>}
      {list.data?.map(r => {
        const better = r.change != null && (r.test.lowerIsBetter ? r.change < 0 : r.change > 0)
        return (
          <article key={r.test.code} className={s.day}>
            <div className={s.grow}>
              <b>{attributes[r.test.attribute]}</b>
              <div className={s.muted}>{r.test.label}</div>
              <div>{r.latest == null ? 'Sem avaliação' : show(r.test, r.latest)}
                {r.change != null && r.change !== 0 && `, ${better ? 'melhorou' : 'piorou'} ${show(r.test, Math.abs(r.change))} desde a primeira avaliação`}</div>
            </div>
            <input aria-label={`Novo resultado: ${r.test.label}`} placeholder={r.test.unit === 's' ? 'mm:ss' : r.test.unit}
              value={values[r.test.code] ?? ''} onChange={e => setValues(v => ({ ...v, [r.test.code]: e.target.value }))} />
            <button className={s.quiet} onClick={() => add(r.test)}>Registrar</button>
          </article>
        )
      })}
      <p role="status">{message}</p>
    </section>
  )
}
