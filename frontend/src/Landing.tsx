import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { api } from './api'
import s from './app.module.css'
import { Chip, Chips, XpBar } from './ui'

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
      <strong className={s.logo}><img className={s.logoMark} src="/logo.svg" alt="" width="34" height="34" />IRON.LOG</strong>
      <h1>Disciplina que dá para medir.</h1>
      <p className={s.lead}>Um sistema de evolução pessoal para planejar treinos, registrar o que você fez e acompanhar o progresso.</p>
      <div className={s.actions}>
        <button type="button" className={s.cta} onClick={demo} disabled={busy}>{busy ? 'Abrindo…' : 'Ver demonstração'}</button>
        <Link className={s.ghost} to="/cadastro">Criar conta grátis</Link>
        <Link className={s.ghost} to="/entrar">Entrar</Link>
      </div>
      <p role="status">{error}</p>
      <section className={s.preview} aria-label="Prévia do produto">
        <p className={s.previewLabel}>Prévia — dados da conta de demonstração</p>
        <div className={s.heroTop}><span className={s.heroLevel}>7</span><span className={s.heroRank}>Aço</span></div>
        <XpBar label="Progresso no nível (exemplo)" value={640} max={900} />
        <div className={s.heroMeta}><span><b>2.140 XP</b> no total</span><span>Faltam <b>260 XP</b> para o nível 8</span></div>
        <Chips><Chip>Hoje: corrida + força</Chip><Chip tone="steel">Missão: 5 km em ritmo leve · +60 XP</Chip><Chip tone="dim">Consistência do mês: 82%</Chip></Chips>
      </section>
      <h2>O que você faz aqui</h2>
      <div className={s.cols}>
        {features.map(([title, text]) => <section className={s.card} key={title}><h3>{title}</h3><p>{text}</p></section>)}
      </div>
      <h2>Como funciona</h2>
      <ol className={s.steps}>
        {steps.map(([title, text]) => <li key={title}><b>{title}</b><br />{text}</li>)}
      </ol>
      <footer className={s.footer}>
        <span>IRON.LOG — disciplina que dá para medir.</span>
        <span>Patentes de Base a Tungstênio · Sem dado, fica vazio.</span>
        <span><Link to="/privacidade">Privacidade</Link> · <Link to="/termos">Termos de uso</Link></span>
      </footer>
    </main>
  )
}
