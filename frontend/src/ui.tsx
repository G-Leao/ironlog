import type { ReactNode } from 'react'
import s from './app.module.css'

export const difficultyNames: Record<string, string> = {
  EASY: 'Fácil', MODERATE: 'Moderado', HARD: 'Difícil', ELITE: 'Elite', EXTREME: 'Extremo',
}

/** Barra de progresso própria: trilho grafite, preenchimento aço com brilho metálico. */
export function XpBar({ value, max, label }: { value: number; max: number; label: string }) {
  const pct = max > 0 ? Math.min(100, Math.max(0, (value / max) * 100)) : 0
  return (
    <div className={s.xpbar} role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={max} aria-valuenow={Math.min(value, max)}>
      <div className={s.xpfill} style={{ width: `${pct}%` }} />
    </div>
  )
}

export function Chip({ children, tone }: { children: ReactNode; tone?: 'steel' | 'dim' }) {
  return <span className={`${s.chip} ${tone === 'steel' ? s.chipSteel : tone === 'dim' ? s.chipDim : ''}`}>{children}</span>
}

export function Chips({ children }: { children: ReactNode }) {
  return <div className={s.chips}>{children}</div>
}

/** Skeleton de carregamento na linguagem da marca (chapa grafite pulsando). */
export function Skeleton({ lines = 3, label = 'Carregando' }: { lines?: number; label?: string }) {
  return (
    <div className={s.skeleton} role="status" aria-label={label}>
      {Array.from({ length: lines }, (_, i) => <div key={i} className={s.skelLine} style={{ width: `${92 - i * 18}%` }} />)}
    </div>
  )
}

export function ErrorRetry({ text, onRetry }: { text: string; onRetry: () => void }) {
  return (
    <div className={s.errorBox} role="alert">
      <p>{text}</p>
      <button type="button" className={s.quiet} onClick={onRetry}>Tentar de novo</button>
    </div>
  )
}

/* Ícones SVG inline discretos (sem dependência nova), traço fino na cor do texto. */
const paths: Record<string, ReactNode> = {
  home: <><path d="M3 11 12 4l9 7" /><path d="M5 10v10h14V10" /></>,
  target: <><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="5" /><circle cx="12" cy="12" r="1" fill="currentColor" /></>,
  dumbbell: <><path d="M7 8v8M17 8v8M4 10v4M20 10v4M7 12h10" /></>,
  flag: <><path d="M5 21V4" /><path d="M5 5h12l-2.5 3.5L17 12H5" /></>,
  chart: <><path d="M4 20V10M10 20V4M16 20v-8M22 20H2" /></>,
}
export function Icon({ name }: { name: keyof typeof paths }) {
  return (
    <svg className={s.icon} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>
  )
}
