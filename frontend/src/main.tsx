import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClientProvider } from '@tanstack/react-query'
import './index.css'
import App from './App'
import { api } from './api/client.ts'
import { createQueryClient } from './api/queryClient.ts'
import { startErrorReports } from './errorReports/errorReports.ts'

if (import.meta.env.PROD) {
  startErrorReports(api.postWithoutCookies)
}

const root = document.getElementById('root')
if (!root) {
  throw new Error('Missing #root element')
}

createRoot(root).render(
  <StrictMode>
    <QueryClientProvider client={createQueryClient()}>
      <App />
    </QueryClientProvider>
  </StrictMode>,
)
