import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, mensajeError } from '../services/api'
import { money } from '../datos'

function MisOrdenes() {
  const [ordenes, setOrdenes] = useState([])
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState('')
  const [detalle, setDetalle] = useState(null)

  useEffect(() => {
    let activo = true
    api.misOrdenes()
      .then((data) => { if (activo) setOrdenes(Array.isArray(data) ? data : []) })
      .catch((e) => { if (activo) setError(mensajeError(e)) })
      .finally(() => { if (activo) setCargando(false) })
    return () => { activo = false }
  }, [])

  const verDetalle = async (id) => {
    try {
      const data = await api.obtenerOrden(id)
      setDetalle(data)
    } catch (e) {
      setError(mensajeError(e))
    }
  }

  return (
    <>
      <h1>Mis órdenes</h1>
      {cargando && <p>Cargando órdenes...</p>}
      {error && <p className="msg">{error}</p>}
      {!cargando && !error && ordenes.length === 0 && <p>No tienes órdenes registradas.</p>}
      {!cargando && ordenes.length > 0 && (
        <div className="table-responsive">
          <table>
            <thead>
              <tr>
                <th>Número</th>
                <th>Fecha</th>
                <th>Estado</th>
                <th>Entrega</th>
                <th>Total</th>
                <th>Acción</th>
              </tr>
            </thead>
            <tbody>
              {ordenes.map((o) => (
                <tr key={o.id}>
                  <td>{o.numero}</td>
                  <td>{o.fechaCreacion ? new Date(o.fechaCreacion).toLocaleString('es-CL') : '-'}</td>
                  <td>{o.estado}</td>
                  <td>{o.tipoEntrega === 'DESPACHO' ? 'Despacho' : 'Retiro en tienda'}</td>
                  <td>{money(o.total)}</td>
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
          <p><b>Estado:</b> {detalle.estado}</p>
          <p><b>Contacto:</b> {detalle.nombreContacto} - {detalle.telefonoContacto}</p>
          <p><b>Entrega:</b> {detalle.tipoEntrega === 'DESPACHO' ? `Despacho (${detalle.direccionEntrega || '-'})` : 'Retiro en tienda'}</p>
          <p><b>Total:</b> {money(detalle.total)}</p>
          <ul>
            {(detalle.items || []).map((it, i) => (
              <li key={i}>{it.nombreProducto} x {it.cantidad} = {money(it.subtotal)}</li>
            ))}
          </ul>
          <button type="button" onClick={() => setDetalle(null)}>Cerrar</button>
        </section>
      )}
      <p style={{ marginTop: 16 }}><Link className="btn" to="/productos">Seguir comprando</Link></p>
    </>
  )
}

export default MisOrdenes
