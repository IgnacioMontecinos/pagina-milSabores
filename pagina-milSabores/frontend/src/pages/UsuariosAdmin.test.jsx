import { describe, expect, it, vi, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import UsuariosAdmin from './UsuariosAdmin'

vi.mock('../useTienda', () => ({
  useTienda: () => ({ sesion: { rol: 'Administrador', authorities: ['ROLE_ADMIN'] } })
}))

vi.mock('../services/api', async () => {
  const actual = await vi.importActual('../services/api')
  return { ...actual, api: { ...actual.api, listarUsuarios: vi.fn() } }
})

import { api } from '../services/api'

describe('UsuariosAdmin', () => {
  beforeEach(() => { vi.clearAllMocks() })

  it('lista usuarios desde backend', async () => {
    api.listarUsuarios.mockResolvedValue([{ username: 'admin', nombre: 'Administrador', authorities: ['ROLE_ADMIN'] }])
    render(<MemoryRouter><UsuariosAdmin /></MemoryRouter>)
    expect(await screen.findByText('admin')).toBeInTheDocument()
    expect(screen.getByText('ROLE_ADMIN')).toBeInTheDocument()
  })

  it('muestra error 403', async () => {
    api.listarUsuarios.mockRejectedValue({ status: 403, message: 'Forbidden' })
    render(<MemoryRouter><UsuariosAdmin /></MemoryRouter>)
    expect(await screen.findByText(/No tienes permisos/)).toBeInTheDocument()
  })
})
