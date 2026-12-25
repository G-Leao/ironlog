import { useState } from 'react'
import s from './app.module.css'

export type P = { date: string; value: number | null }
type Props = { data: P[]; label: string; format?: (n: number) => string; unit?: string }

const W = 600, H = 190, PAD = 34
const short = (d: string) => d.slice(8, 10) + '/' + d.slice(5, 7)

function frame(data: P[], zeroBased: boolean) {
  const values = data.map(d => d.value).filter((v): v is number => v != null)
  const max = Math.max(...values, zeroBased ? 1 : -Infinity)
  const min = zeroBased ? 0 : Math.min(...values)
  const span = max - min || 1
  return { max, min, y: (v: number) => H - PAD - ((v - min) / span) * (H - PAD * 2) }
}

function Axes({ data, max, min, format, y }: { data: P[]; max: number; min: number; format: (n: number) => string; y: (v: number) => number }) {
  const mid = (max + min) / 2
  return (
    <>
      {[max, mid, min].map((v, i) => (
        <line key={i} x1="0" x2={W} y1={y(v)} y2={y(v)} className={i === 2 ? s.axis : s.gridLine} />
      ))}
      <text x="0" y="14">{format(max)}</text>
      <text x="0" y={H - PAD - 6}>{format(min)}</text>
      <text x="0" y={H - 8}>{short(data[0].date)}</text>
      <text x={W} y={H - 8} textAnchor="end">{short(data[data.length - 1].date)}</text>
    </>
  )
}

function Selected({ point, format }: { point: P | null; format: (n: number) => string }) {
  return (
    <p className={s.chartValue} role="status">
      {point && point.value != null
        ? <>{short(point.date)}: <b>{format(point.value)}</b></>
        : <span>Toque num ponto do gráfico para ver o valor.</span>}
    </p>
  )
}

export function BarChart({ data, label, format = String }: Props) {
  const [sel, setSel] = useState<number | null>(null)
  if (!data.length) return <p className={s.muted}>Sem dados ainda.</p>
  const { max, min, y } = frame(data, true)
  const slot = W / data.length
  return (
    <>
      <svg className={s.chart} viewBox={`0 0 ${W} ${H}`} role="img" aria-label={label}>
        <title>{label}</title>
        <Axes data={data} max={max} min={min} format={format} y={y} />
        {data.map((d, i) => d.value ? (
          <rect key={i} className={`${s.barRect} ${s.hit} ${sel === i ? s.barSel : ''}`}
            x={i * slot + slot * 0.15} width={slot * 0.7} y={y(d.value)} height={H - PAD - y(d.value)}
            tabIndex={0} role="button" aria-label={`${short(d.date)}: ${format(d.value)}`}
            onClick={() => setSel(i)} onFocus={() => setSel(i)}>
            <title>{`${short(d.date)}: ${format(d.value)}`}</title>
          </rect>) : null)}
      </svg>
      <Selected point={sel != null ? data[sel] : null} format={format} />
    </>
  )
}

export function LineChart({ data, label, format = String }: Props) {
  const [sel, setSel] = useState<number | null>(null)
  if (!data.some(d => d.value != null)) return <p className={s.muted}>Sem dados ainda.</p>
  const { max, min, y } = frame(data, false)
  const x = (i: number) => data.length === 1 ? W / 2 : (i / (data.length - 1)) * (W - 24) + 12
  // Valores ausentes quebram a linha: não se inventa ponto onde não há registro.
  const segments: string[][] = [[]]
  data.forEach((d, i) => { if (d.value == null) segments.push([]); else segments[segments.length - 1].push(`${x(i)},${y(d.value)}`) })
  const lastIdx = data.map((d, i) => d.value != null ? i : -1).filter(i => i >= 0).pop()
  return (
    <>
      <svg className={s.chart} viewBox={`0 0 ${W} ${H}`} role="img" aria-label={label}>
        <title>{label}</title>
        <Axes data={data} max={max} min={min} format={format} y={y} />
        {segments.filter(p => p.length > 1).map((p, i) => <polyline key={i} className={s.lineStroke} points={p.join(' ')} />)}
        {data.map((d, i) => d.value != null && (
          <g key={i}>
            <rect className={s.hit} x={x(i) - 16} y={y(d.value) - 16} width="32" height="32" fill="transparent"
              tabIndex={0} role="button" aria-label={`${short(d.date)}: ${format(d.value)}`}
              onClick={() => setSel(i)} onFocus={() => setSel(i)} />
            <circle className={sel === i ? s.dotSel : i === lastIdx ? s.dotLast : s.dot}
              cx={x(i)} cy={y(d.value)} r={i === lastIdx || sel === i ? 6 : 4} pointerEvents="none">
              <title>{`${short(d.date)}: ${format(d.value)}`}</title>
            </circle>
          </g>))}
      </svg>
      <Selected point={sel != null ? data[sel] : null} format={format} />
    </>
  )
}
