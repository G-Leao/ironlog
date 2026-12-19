export const br = (d: string) => d.split('-').reverse().join('/')
export const pace = (sec: number) => { const r = Math.round(sec); return `${Math.floor(r / 60)}:${String(r % 60).padStart(2, '0')}/km` }
export type Best = { metric: string; subject: string; value: number }
export const metricName: Record<string, string> = { RUN_LONGEST: 'Corrida mais longa', RUN_BEST_PACE: 'Melhor ritmo (3 km ou mais)', MAX_LOAD: 'Carga máxima', MAX_REPS: 'Máximo de repetições sem carga' }
export const bestText = (b: Best) => b.metric === 'RUN_LONGEST' ? `${(b.value / 1000).toFixed(2)} km` : b.metric === 'RUN_BEST_PACE' ? pace(b.value) : b.metric === 'MAX_LOAD' ? `${b.value} kg` : `${b.value} reps`
