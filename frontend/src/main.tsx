import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Route, Routes } from 'react-router'
import { Auth } from './Auth'
import { Home } from './Home'

const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={client}>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/entrar" element={<Auth key="login" mode="login" />} />
          <Route path="/cadastro" element={<Auth key="register" mode="register" />} />
          <Route path="/esqueci" element={<Auth key="forgot" mode="forgot" />} />
          <Route path="/redefinir-senha" element={<Auth key="reset" mode="reset" />} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
