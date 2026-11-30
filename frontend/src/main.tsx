import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
// Tipografías incluidas en el proyecto: Faro no hace ninguna petición a internet
import '@fontsource-variable/literata/opsz.css'
import '@fontsource/atkinson-hyperlegible/400.css'
import '@fontsource/atkinson-hyperlegible/700.css'
import './index.css'
import App from './App.tsx'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
