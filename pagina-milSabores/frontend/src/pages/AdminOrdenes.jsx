import { useEffect, useState } from 'react'
import { api, mensajeError } from '../services/api'
import { money } from '../datos'
import { useTienda } from '../useTienda'

const ESTADOS = ['RECIBIDA', 'EN_PREPARACION', 'LISTA', 'ENTREGADA', 'CANCELADA']

function AdminOrdenes() {
  const { cargarProductos } = useTienda()
  const [ordenes, setOrdenes] = useState([])
  const [filtro, setFiltro] = useState('')
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState('')
  const [msg, setMsg] = useState({ texto: '', ok: false })
  const [detalle, setDetalle] = useState(null)
  const [guardando, setGuardando] = useState(null)

  const cargar = async (estado = filtro) => {
    setCargando(true)
    setError('')
    try {
      const data = await api.listarOrdenesAdmin(estado || undefined)
      setOrdenes(Array.isArray(data) ? data : [])
    } catch (e) {
      setError(mensajeError(e))
    } finally {
      setCargando(false)
    }
  }

  useEffect(() => { cargar('') }, [])

  const verDetalle = async (id) => {
    try {
      setDetalle(await api.obtenerOrden(id))
    } catch (e) {
      setMsg({ texto: mensajeError(e), ok: false })
    }
  }

  const cambiarEstado = async (orden, nuevoEstado) => {
    if (!nuevoEstado || nuevoEstado === orden.estado) return
    setGuardando(orden.id)
    setMsg({ texto: '', ok: false })
    try {
      const actualizada = await api.cambiarEstadoOrden(orden.id, nuevoEstado)
      setOrdenes((prev) => prev.map((o) => (o.id === orden.id ? actualizada : o)))
      if (detalle?.id === orden.id) setDetalle(actualizada)
      setMsg({ texto: `Orden ${actualizada.numero} actualizada a ${actualizada.estado}.`, ok: true })
      if (nuevoEstado === 'CANCELADA') await cargarProductos()
    } catch (e) {
      setMsg({ texto: mensajeError(e), ok: false })
    } finally {
      setGuardando(null)
    }
  }

  return (
    <>
      <h1>Administración de órdenes</h1>
      {msg.texto && <p className={msg.ok ? 'msg ok' : 'msg'}>{msg.texto}</p>}
      <div style={{ marginBottom: 12 }}>
        <label>Filtrar por estado </label>
        <select value={filtro} onChange={(e) => { setFiltro(e.target.value); cargar(e.target.value) }}>
          <option value="">Todas</option>
          {ESTADOS.map((e) => <option key={e} value={e}>{e}</option>)}
        </select>
      </div>
      {cargando && <p>Cargando órdenes...</p>}
      {error && <p className="msg">{error}</p>}
      {!cargando && !error && ordenes.length === 0 && <p>No hay órdenes para mostrar.</p>}
      {!cargando && ordenes.length > 0 && (
        <div className="table-responsive">
          <table>
            <thead>
              <tr>
                <th>Número</th><th>Fecha</th><th>Contacto</th><th>Entrega</th><th>Total</th><th>Estado</th><th>Acciones</th>
              </tr>
            </thead>
            <tbody>
              {ordenes.map((o) => (
                <tr key={o.id}>
                  <td>{o.numero}</td>
                  <td>{o.fechaCreacion ? new Date(o.fechaCreacion).toLocaleString('es-CL') : '-'}</td>
                  <td>{o.nombreContacto}<br /><small>{o.telefonoContacto}</small></td>
                  <td>{o.tipoEntrega === 'DESPACHO' ? 'Despacho' : 'Retiro en tienda'}</td>
                  <td>{money(o.total)}</td>
                  <td>
                    <select
                      value={o.estado}
                      disabled={guardando === o.id || o.estado === 'ENTREGADA' || o.estado === 'CANCELADA'}
                      onChange={(e) => cambiarEstado(o, e.target.value)}
                    >
                      {ESTADOS.map((e) => <option key={e} value={e}>{e}</option>)}
                    </select>
                  </td>
                  <td><button type="button" onClick={() => verDetalle(o.id)}>Ver</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {detalle && (
        <section className="admin-box" style={{ marginTop: 20, textAlign: 'left' }}>
          <h2>Detalle {detalle.numero}</h2>
          <p><b>Cliente:</b> {detalle.nombreContacto} ({detalle.telefonoContacto}) {detalle.correoContacto || ''}</p>
          <p><b>Entrega:</b> {detalle.tipoEntrega === 'DESPACHO' ? `Despacho - ${detalle.direccionEntrega || ''} ${detalle.comunaEntrega || ''} ${detalle.regionEntrega || ''}` : 'Retiro en tienda'}</p>
          <p><b>Comentarios:</b> {detalle.comentarios || '-'}</p>
          <p><b>Estado:</b> {detalle.estado}</p>
          <p><b>Total:</b> {money(detalle.total)}</p>
          <ul>
            {(detalle.items || []).map((it, i) => (
              <li key={i}>{it.codigoProducto ? `${it.codigoProducto} - ` : ''}{it.nombreProducto} x {it.cantidad} = {money(it.subtotal)}</li>
            ))}
          </ul>
          <button type="button" onClick={() => setDetalle(null)}>Cerrar</button>
        </section>
      )}
    </>
  )
}

export default AdminOrdenes
