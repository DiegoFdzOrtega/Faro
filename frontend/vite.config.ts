import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// En desarrollo, Vite reenvía la API al backend de Spring Boot (puerto 8090).
// La web usa el 5174 para poder tener Mise Pro (5173) abierto a la vez.
export default defineConfig({
  plugins: [react()],
  server: { port: 5174, proxy: { '/api': 'http://localhost:8090' } },
})
