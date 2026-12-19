import s from './app.module.css'

export type P = { date: string; value: number | null }
type Props = { data: P[]; label: string; format?: (n: number) => string; unit?: string }

const W = 600, H = 170, PAD = 28
const short = (d: string) => d.slice(8, 10) + '/' + d.slice(5, 7)

function frame(data: P[], zeroBased: boolean) {
  const values = data.map(d => d.value).filter((v): v is number => v != null)
  const max = Math.max(...values, zeroBased ? 1 : -Infinity)
  const min = zeroBased ? 0 : Math.min(...values)
  const span = max - min || 1
  return { max, min, y: (v: number) => H - PAD - ((v - min) / span) * (H - PAD * 2) }
}

function Axes({ data, max, min, format }: { data: P[]; max: number; min: number; format: (n: number) => string }) {
  return (
    <>
      <line x1="0" x2={W} y1={H - PAD} y2={H - PAD} className={s.axis} />
      <text x="0" y="12">{format(max)}</text>
      <text x="0" y={H - PAD - 4}>{format(min)}</text>
      <text x="0" y={H - 6}>{short(data[0].date)}</text>
      <text x={W} y={H - 6} textAnchor="end">{short(data[data.length - 1].date)}</text>
    </>
  )
}

export function BarChart({ data, label, format = String }: Props) {
  if (!data.length) return <p className={s.muted}>Sem dados ainda.</p>
  const { max, min, y } = frame(data, true)
  const slot = W / data.length
  return (
    <svg className={s.chart} viewBox={`0 0 ${W} ${H}`} role="img" aria-label={label}>
      <title>{label}</title>
      <Axes data={data} max={max} min={min} format={format} />
      {data.map((d, i) => d.value ? (
        <rect key={i} className={s.barRect} x={i * slot + slot * 0.15} width={slot * 0.7} y={y(d.value)} height={H - PAD - y(d.value)}>
          <title>{`${short(d.date)}: ${format(d.value)}`}</title>
        </rect>) : null)}
    </svg>
  )
}

export function LineChart({ data, label, format = String }: Props) {
  if (!data.some(d => d.value != null)) return <p className={s.muted}>Sem dados ainda.</p>
  const { max, min, y } = frame(data, false)
  const x = (i: number) => data.length === 1 ? W / 2 : (i / (data.length - 1)) * (W - 16) + 8
  // Valores ausentes quebram a linha: não se inventa ponto onde não há registro.
  const segments: string[][] = [[]]
  data.forEach((d, i) => { if (d.value == null) segments.push([]); else segments[segments.length - 1].push(`${x(i)},${y(d.value)}`) })
  return (
    <svg className={s.chart} viewBox={`0 0 ${W} ${H}`} role="img" aria-label={label}>
      <title>{label}</title>
      <Axes data={data} max={max} min={min} format={format} />
      {segments.filter(p => p.length > 1).map((p, i) => <polyline key={i} className={s.lineStroke} points={p.join(' ')} />)}
      {data.map((d, i) => d.value != null && (
        <circle key={i} className={s.dot} cx={x(i)} cy={y(d.value)} r="3.5"><title>{`${short(d.date)}: ${format(d.value)}`}</title></circle>))}
    </svg>
  )
}
