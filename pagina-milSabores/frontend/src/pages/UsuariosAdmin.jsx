import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useTienda } from '../useTienda'
import { api, mensajeError } from '../services/api'

function UsuariosAdmin() {
  const { sesion } = useTienda()
  const [usuarios, setUsuarios] = useState([])
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let activo = true
    const cargar = async () => {
      setCargando(true)
      setError('')
      try {
        const datos = await api.listarUsuarios()
        if (activo) setUsuarios(Array.isArray(datos) ? datos : [])
      } catch (e) {
        if (!activo) return
        if (e?.status === 401 || e?.status === 403) setError(mensajeError(e))
        else setError(mensajeError(e))
      } finally {
        if (activo) setCargando(false)
      }
    }
    cargar()
    return () => { activo = false }
  }, [])

  if (sesion?.rol !== 'Administrador') return <Navigate to="/admin" replace />

  return (
    <>
      <h1>Usuarios</h1>
      {cargando && <p>Cargando usuarios...</p>}
      {error && <p className="msg">{error}</p>}
      {!cargando && !error && usuarios.length === 0 && <p>No hay usuarios registrados.</p>}
      {!cargando && !error && usuarios.length > 0 && (
        <div className="table-responsive">
          <table>
            <thead>
              <tr>
                <th>Usuario</th>
                <th>Nombre</th>
                <th>Rol</th>
              </tr>
            </thead>
            <tbody>
              {usuarios.map((u) => (
                <tr key={u.username}>
                  <td>{u.username}</td>
                  <td>{u.nombre}</td>
                  <td>{(u.authorities || []).join(', ')}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}

export default UsuariosAdmin
