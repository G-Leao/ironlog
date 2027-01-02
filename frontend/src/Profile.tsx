import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useNavigate, useOutletContext } from 'react-router'
import { api, type Me } from './api'
import { Indicators } from './Indicators'
import { ProfileExtras } from './ProfileExtras'
import s from './app.module.css'

export function Profile() {
  const me = useOutletContext<Me>()
  const client = useQueryClient()
  const [name, setName] = useState(me.name)
  const [timezone, setTimezone] = useState(me.timezone)
  const [message, setMessage] = useState('')
  const [version, setVersion] = useState(0)
  const [deletePassword, setDeletePassword] = useState('')
  const navigate = useNavigate()
  const [hasPhoto, setHasPhoto] = useState(true)
  const zones = [...new Set([me.timezone, ...Intl.supportedValuesOf('timeZone')])]

  const run = async (task: () => Promise<unknown>, done: string) => {
    setMessage('')
    try { await task(); setMessage(done) }
    catch { setMessage('Não foi possível concluir. Confira os dados e tente de novo.') }
  }
  const refreshPhoto = () => { setHasPhoto(true); setVersion(Date.now()) }

  const save = (e: FormEvent) => {
    e.preventDefault()
    if (!name.trim()) return setMessage('Informe seu nome.')
    run(async () => {
      await api('/api/profile', 'PUT', { name, timezone })
      await client.invalidateQueries({ queryKey: ['me'] })
    }, 'Perfil salvo.')
  }

  const upload = (file?: File) => {
    if (!file) return
    if (file.size > 2 * 1024 * 1024) return setMessage('A foto precisa ter no máximo 2 MB.')
    const data = new FormData()
    data.append('file', file)
    run(async () => { await api('/api/profile/photo', 'PUT', data); refreshPhoto() }, 'Foto salva.')
  }

  return (
    <>
      <h1>Perfil</h1>
      {hasPhoto
        ? <img className={s.photo} src={`/api/profile/photo?v=${version}`} alt="Sua foto" onError={() => setHasPhoto(false)} />
        : <p className={s.muted}>Sem foto.</p>}
      <div className={s.panel}>
        <label>Trocar foto (JPEG ou PNG)
          <input type="file" accept="image/jpeg,image/png" onChange={e => { upload(e.target.files?.[0]); e.target.value = '' }} />
        </label>
        {hasPhoto && <button className={s.quiet} onClick={() => run(async () => {
          await api('/api/profile/photo', 'DELETE'); setHasPhoto(false)
        }, 'Foto removida.')}>Remover foto</button>}
      </div>
      <form className={s.panel} onSubmit={save}>
        <label>Nome<input value={name} maxLength={80} onChange={e => setName(e.target.value)} /></label>
        <label>Fuso horário
          <select value={timezone} onChange={e => setTimezone(e.target.value)}>
            {zones.map(z => <option key={z}>{z}</option>)}
          </select>
        </label>
        <button className={s.primary}>Salvar perfil</button>
      </form>
      <p role="status">{message}</p>
      <div className={s.panel}>
        <h2>Seus dados</h2>
        <p className={s.muted}>Exporte tudo o que a conta guarda, em JSON, ou exclua a conta e todos os registros. Veja a <a href="/privacidade">Política de Privacidade</a> e os <a href="/termos">Termos de Uso</a>.</p>
        <button className={s.quiet} onClick={() => run(async () => {
          const res = await fetch('/api/account/export')
          if (!res.ok) throw new Error(String(res.status))
          const url = URL.createObjectURL(await res.blob())
          const a = document.createElement('a')
          a.href = url; a.download = 'ironlog-meus-dados.json'; a.click()
          URL.revokeObjectURL(url)
        }, 'Exportação baixada.')}>Exportar meus dados</button>
        <label>Senha para excluir a conta
          <input type="password" autoComplete="current-password" value={deletePassword} onChange={e => setDeletePassword(e.target.value)} />
        </label>
        <button className={s.quiet} disabled={!deletePassword} onClick={() => {
          if (!window.confirm('Excluir a conta apaga todos os seus registros. Continuar?')) return
          run(async () => {
            await api('/api/account', 'DELETE', { password: deletePassword })
            client.clear(); navigate('/entrar')
          }, 'Conta excluída.')
        }}>Excluir minha conta</button>
      </div>
      <ProfileExtras />
      <Indicators />
    </>
  )
}
