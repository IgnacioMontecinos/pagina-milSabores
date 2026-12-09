import { describe, it, expect, beforeEach, vi } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'
import RutaProtegida from './RutaProtegida'
import { TiendaProvider } from '../tienda'
import { AuthProvider } from '../AuthContext'

const respuesta = (cuerpo, status = 200) =>
  Promise.resolve({ status, ok: status >= 200 && status < 300, json: () => Promise.resolve(cuerpo) })

function renderizarRutaAdmin() {
  return render(
    <AuthProvider>
      <TiendaProvider>
        <MemoryRouter initialEntries={['/admin']}>
          <Routes>
            <Route path="/login" element={<h1>Inicio de sesion</h1>} />
            <Route path="/admin" element={<RutaProtegida><h1>Panel de administracion</h1></RutaProtegida>} />
          </Routes>
        </MemoryRouter>
      </TiendaProvider>
    </AuthProvider>,
  )
}

describe('RutaProtegida', () => {
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
    vi.stubGlobal('fetch', vi.fn(() => respuesta([])))
  })

  it('redirige al login cuando no hay sesion', async () => {
    renderizarRutaAdmin()
    expect(await screen.findByRole('heading', { name: 'Inicio de sesion' })).toBeInTheDocument()
  })

  it('permite el acceso cuando la sesion tiene ROLE_ADMIN', async () => {
    localStorage.setItem('jwt', 'token-admin')
    vi.stubGlobal('fetch', vi.fn((url) => {
      if (String(url).endsWith('/auth/me')) return respuesta({ username: 'admin', nombre: 'Administrador', authorities: ['ROLE_ADMIN'] })
      return respuesta([])
    }))
    renderizarRutaAdmin()
    expect(await screen.findByText('Panel de administracion')).toBeInTheDocument()
  })

  it('redirige al login cuando la sesion es de rol Cliente', async () => {
    localStorage.setItem('jwt', 'token-user')
    vi.stubGlobal('fetch', vi.fn((url) => {
      if (String(url).endsWith('/auth/me')) return respuesta({ username: 'user', nombre: 'Cliente', authorities: ['ROLE_USER'] })
      return respuesta([])
    }))
    renderizarRutaAdmin()
    await waitFor(() => expect(screen.getByRole('heading', { name: 'Inicio de sesion' })).toBeInTheDocument())
  })
})
