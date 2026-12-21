import { useQuery } from '@tanstack/react-query'
import { useOutletContext } from 'react-router'
import { api, type Me } from './api'
import s from './app.module.css'

type Achievement = { code: string; name: string; description: string; earnedAt: string | null }
type Progression = { history: { amount: number; reason: string; createdAt: string }[] }

export function ProfileExtras() {
  const me = useOutletContext<Me>()
  const achievements = useQuery({ queryKey: ['achievements'], queryFn: () => api<Achievement[]>('/api/achievements') })
  const progression = useQuery({ queryKey: ['progression'], queryFn: () => api<Progression>('/api/progression') })
  const earned = achievements.data?.filter(a => a.earnedAt).length ?? 0

  return (
    <>
      <p className={s.muted}>Membro desde {new Date(me.joinedAt).toLocaleDateString('pt-BR')}.</p>
      <section>
        <h2>Conquistas{achievements.data && ` (${earned} de ${achievements.data.length})`}</h2>
        {achievements.isError && <p>Não foi possível carregar as conquistas.</p>}
        <div className={s.cols}>
          {achievements.data?.map(a => (
            <article key={a.code} className={s.card} style={a.earnedAt ? undefined : { opacity: 0.5 }}>
              <b>{a.name}</b>
              <div className={s.muted}>{a.description}</div>
              <div>{a.earnedAt ? `Conquistada em ${new Date(a.earnedAt).toLocaleDateString('pt-BR')}` : 'Ainda não conquistada'}</div>
            </article>
          ))}
        </div>
      </section>
      <section>
        <h2>Histórico de XP</h2>
        {progression.data?.history.length === 0 && <p className={s.muted}>Nenhum XP ainda.</p>}
        <ul>{progression.data?.history.map(h => (
          <li key={h.createdAt + h.reason}>{new Date(h.createdAt).toLocaleDateString('pt-BR')}: {h.amount > 0 ? '+' : ''}{h.amount} XP, {h.reason}</li>))}</ul>
      </section>
    </>
  )
}
