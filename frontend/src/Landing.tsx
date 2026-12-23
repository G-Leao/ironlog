import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { api } from './api'
import s from './app.module.css'

const features = [
  ['Missões', 'Crie missões ou aceite sugestões do sistema e ganhe XP pelo que concluir.'],
  ['Treinos e recordes', 'Registre treinos e avaliações físicas. Os recordes saem dos seus registros.'],
  ['Desafios e consistência', 'Assuma metas com prazo e veja quanto do planejado você cumpriu.'],
  ['Progresso', 'Gráficos, níveis e conquistas calculados com dados reais. Sem dado, fica vazio.'],
]
const steps = [
  ['Monte sua semana', 'Marque os dias de treino e de descanso.'],
  ['Execute e registre', 'Anote cada treino e conclua suas missões.'],
  ['Acompanhe a evolução', 'Veja recordes, consistência e patente, de Base a Tungstênio.'],
]

export function Landing() {
  const client = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  // Login normal, com as credenciais públicas da conta de demonstração.
  const demo = async () => {
    setBusy(true)
    setError('')
    try {
      await api('/api/auth/login', 'POST', new URLSearchParams({ username: 'demo@ironlog.dev', password: 'Demo@2026' }))
      await client.resetQueries()
    } catch {
      setError('A demonstração não abriu. Tente de novo em instantes.')
      setBusy(false)
    }
  }

  return (
    <main className={s.landing}>
      <strong className={s.logo}>IRON.LOG</strong>
      <h1>Disciplina que dá para medir.</h1>
      <p className={s.lead}>Um sistema de evolução pessoal para planejar treinos, registrar o que você fez e acompanhar o progresso.</p>
      <div className={s.actions}>
        <Link className={s.cta} to="/cadastro">Criar conta grátis</Link>
        <Link className={s.ghost} to="/entrar">Entrar</Link>
        <button type="button" className={s.ghost} onClick={demo} disabled={busy}>{busy ? 'Abrindo…' : 'Ver demonstração'}</button>
      </div>
      <p role="status">{error}</p>
      <h2>O que você faz aqui</h2>
      <div className={s.cols}>
        {features.map(([title, text]) => <section className={s.card} key={title}><h3>{title}</h3><p>{text}</p></section>)}
      </div>
      <h2>Como funciona</h2>
      <ol className={s.steps}>
        {steps.map(([title, text]) => <li key={title}><b>{title}</b><br />{text}</li>)}
      </ol>
    </main>
  )
}
