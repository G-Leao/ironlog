import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { lazy, StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Route, Routes } from 'react-router'
import { Auth } from './Auth'
import { Home } from './Home'
import { Privacy, Terms } from './Legal'
import { Shell } from './Shell'

const Challenges = lazy(() => import('./Challenges').then(m => ({ default: m.Challenges })))
const Missions = lazy(() => import('./Missions').then(m => ({ default: m.Missions })))
const Training = lazy(() => import('./Training').then(m => ({ default: m.Training })))
const Profile = lazy(() => import('./Profile').then(m => ({ default: m.Profile })))
const Progress = lazy(() => import('./Progress').then(m => ({ default: m.Progress })))
const Week = lazy(() => import('./Week').then(m => ({ default: m.Week })))

const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={client}>
      <BrowserRouter>
        <Routes>
          <Route element={<Shell />}>
            <Route path="/" element={<Home />} />
            <Route path="/missoes" element={<Missions />} />
            <Route path="/treinos" element={<Training />} />
            <Route path="/desafios" element={<Challenges />} />
            <Route path="/progresso" element={<Progress />} />
            <Route path="/semana" element={<Week />} />
            <Route path="/perfil" element={<Profile />} />
          </Route>
          <Route path="/privacidade" element={<Privacy />} />
          <Route path="/termos" element={<Terms />} />
          <Route path="/entrar" element={<Auth key="login" mode="login" />} />
          <Route path="/cadastro" element={<Auth key="register" mode="register" />} />
          <Route path="/esqueci" element={<Auth key="forgot" mode="forgot" />} />
          <Route path="/redefinir-senha" element={<Auth key="reset" mode="reset" />} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
