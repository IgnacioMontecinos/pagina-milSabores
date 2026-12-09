import { describe, expect, it, vi, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import Registro from './Registro'
import { AuthProvider } from '../AuthContext'

vi.mock('../services/api', async () => {
  const actual = await vi.importActual('../services/api')
  return {
    ...actual,
    api: {
      ...actual.api,
      registro: vi.fn(),
      me: vi.fn(),
      login: vi.fn(),
    },
  }
})

import { api, tokenApi } from '../services/api'

function renderizarRegistro() {
  return render(
    <AuthProvider>
      <MemoryRouter>
        <Registro />
      </MemoryRouter>
    </AuthProvider>,
  )
}

async function llenarCamposObligatorios(container) {
  await userEvent.type(container.querySelector('#run'), '1234567-4')
  await userEvent.type(container.querySelector('#nombre'), 'Ana')
  await userEvent.type(container.querySelector('#apellidos'), 'Pérez Soto')
  await userEvent.type(container.querySelector('#correo'), 'ana@gmail.com')
  await userEvent.type(container.querySelector('#password'), '123456')
  await userEvent.type(container.querySelector('#direccion'), 'Calle Falsa 123')
}

describe('Registro', () => {
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
    vi.clearAllMocks()
  })

  it('pide seleccionar una regi��n cuando no estǭ elegida', async () => {
    const { container } = renderizarRegistro()
    await llenarCamposObligatorios(container)
    await userEvent.click(screen.getByRole('button', { name: 'Guardar' }))
    expect(screen.getByText('Debe seleccionar una regi��n')).toBeInTheDocument()
  })

  it('pide seleccionar una comuna cuando falta la comuna', async () => {
    const { container } = renderizarRegistro()
    await llenarCamposObligatorios(container)
    await userEvent.selectOptions(container.querySelector('#region'), 'Metropolitana de Santiago')
    await userEvent.click(screen.getByRole('button', { name: 'Guardar' }))
    expect(screen.getByText('Debe seleccionar una comuna')).toBeInTheDocument()
  })

  it('registra usando backend y guarda JWT sin crear usuario local', async () => {
    api.registro.mockResolvedValue({ token: 'jwt-registro', username: 'ana@gmail.com', nombre: 'Ana Pérez Soto', authorities: ['ROLE_USER'] })
    api.me.mockResolvedValue({ username: 'ana@gmail.com', nombre: 'Ana Pérez Soto', authorities: ['ROLE_USER'] })

    const { container } = renderizarRegistro()
    await llenarCamposObligatorios(container)
    await userEvent.selectOptions(container.querySelector('#region'), 'Metropolitana de Santiago')
    await userEvent.selectOptions(container.querySelector('#comuna'), 'Santiago')
    await userEvent.click(screen.getByRole('button', { name: 'Guardar' }))

    expect(api.registro).toHaveBeenCalled()
    const payload = api.registro.mock.calls[0][0]
    expect(payload.username).toBe('ana@gmail.com')
    expect(payload.password).toBe('123456')
    expect(payload.rol).toBeUndefined()
    expect(tokenApi.leer()).toBe('jwt-registro')
    expect(localStorage.getItem('usuarios')).toBeNull()
  })

  it('muestra error de duplicado desde backend', async () => {
    api.registro.mockRejectedValue({ status: 400, message: 'Ya existe un usuario con ese nombre de usuario.' })
    const { container } = renderizarRegistro()
    await llenarCamposObligatorios(container)
    await userEvent.selectOptions(container.querySelector('#region'), 'Metropolitana de Santiago')
    await userEvent.selectOptions(container.querySelector('#comuna'), 'Santiago')
    await userEvent.click(screen.getByRole('button', { name: 'Guardar' }))
    expect(await screen.findByText('Ya existe un usuario con ese nombre de usuario.')).toBeInTheDocument()
  })
})
