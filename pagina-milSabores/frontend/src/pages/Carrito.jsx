import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { money } from '../datos'
import { useTienda } from '../useTienda'
import { useAuth } from '../contextoAuth'
import ImagenProducto from '../components/ImagenProducto'

const FORM_INICIAL = {
  nombreContacto: '',
  telefonoContacto: '',
  correoContacto: '',
  tipoEntrega: 'RETIRO_EN_TIENDA',
  direccionEntrega: '',
  comunaEntrega: '',
  regionEntrega: '',
  comentarios: '',
}

function Carrito() {
  const { carrito, productos, quitarDelCarrito, cambiarCantidad, confirmarCompra } = useTienda()
  const auth = useAuth()
  const [form, setForm] = useState(FORM_INICIAL)
  const [msg, setMsg] = useState({ texto: '', ok: false })
  const [enviando, setEnviando] = useState(false)
  const [ordenCreada, setOrdenCreada] = useState(null)

  const total = useMemo(() => carrito.reduce((t, x) => {
    const p = productos.find((y) => y.id === x.id)
    return p ? t + p.precio * x.cantidad : t
  }, 0), [carrito, productos])

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }))

  const validar = () => {
    if (!form.nombreContacto.trim()) return 'El nombre de contacto es obligatorio.'
    if (!form.telefonoContacto.trim()) return 'El teléfono de contacto es obligatorio.'
    if (form.correoContacto.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.correoContacto.trim())) {
      return 'El correo de contacto no es válido.'
    }
    if (form.tipoEntrega === 'DESPACHO' && !form.direccionEntrega.trim()) {
      return 'La dirección es obligatoria para despacho.'
    }
    if (!carrito.length) return 'El carrito está vacío.'
    return null
  }

  const pagar = async (e) => {
    e.preventDefault()
    if (enviando) return
    const error = validar()
    if (error) return setMsg({ texto: error, ok: false })

    setEnviando(true)
    setMsg({ texto: '', ok: false })
    const r = await confirmarCompra({
      nombreContacto: form.nombreContacto.trim(),
      telefonoContacto: form.telefonoContacto.trim(),
      correoContacto: form.correoContacto.trim(),
      tipoEntrega: form.tipoEntrega,
      direccionEntrega: form.direccionEntrega.trim(),
      comunaEntrega: form.comunaEntrega.trim(),
      regionEntrega: form.regionEntrega.trim(),
      comentarios: form.comentarios.trim(),
    })
    setEnviando(false)

    if (r.ok) {
      setOrdenCreada(r.orden)
      setForm(FORM_INICIAL)
      setMsg({ texto: '', ok: true })
    } else {
      setMsg({ texto: r.error || 'No se pudo crear la orden.', ok: false })
    }
  }

  if (ordenCreada) {
    return (
      <>
        <h1>Compra confirmada</h1>
        <p className="msg ok">Tu orden fue registrada correctamente.</p>
        <section className="admin-box">
          <p><b>Número de orden:</b> {ordenCreada.numero}</p>
          <p><b>Estado:</b> {ordenCreada.estado}</p>
          <p><b>Tipo de entrega:</b> {ordenCreada.tipoEntrega === 'DESPACHO' ? 'Despacho' : 'Retiro en tienda'}</p>
          <p><b>Total:</b> {money(ordenCreada.total)}</p>
        </section>
        <p><Link className="btn" to="/mis-ordenes">Ver mis órdenes</Link></p>
      </>
    )
  }

  if (!carrito.length) {
    return (
      <>
        <h1>Mi carrito</h1>
        {msg.texto && <p className={msg.ok ? 'msg ok' : 'msg'}>{msg.texto}</p>}
        <p>Tu carrito está vacío.</p>
        <p><Link className="btn" to="/productos">Ver productos</Link></p>
      </>
    )
  }

  return (
    <>
      <h1>Mi carrito de compras</h1>

      {carrito.map((x) => {
        const p = productos.find((y) => y.id === x.id)
        if (!p) return null
        return (
          <div className="cart-item" key={x.id}>
            <ImagenProducto producto={p} />
            <div>
              <h3>{p.nombre}</h3>
              <p>{money(p.precio)}</p>
              <button type="button" onClick={() => cambiarCantidad(p.id, -1)}>-</button>
              <b>{x.cantidad}</b>
              <button type="button" onClick={() => cambiarCantidad(p.id, 1)}>+</button>
            </div>
            <button type="button" onClick={() => quitarDelCarrito(p.id)}>Eliminar</button>
          </div>
        )
      })}

      <p className="total">Total: {money(total)}</p>

      {!auth?.autenticado ? (
        <section className="admin-box">
          <p>Debes iniciar sesión para confirmar tu compra.</p>
          <p><Link className="btn" to="/login">Iniciar sesión</Link></p>
        </section>
      ) : (
        <form onSubmit={pagar}>
          <h2>Datos de entrega</h2>
          <label>Nombre de contacto</label>
          <input value={form.nombreContacto} onChange={set('nombreContacto')} maxLength={120} />
          <label>Teléfono de contacto</label>
          <input value={form.telefonoContacto} onChange={set('telefonoContacto')} maxLength={30} />
          <label>Correo de contacto (opcional)</label>
          <input value={form.correoContacto} onChange={set('correoContacto')} maxLength={120} />
          <label>Tipo de entrega</label>
          <select value={form.tipoEntrega} onChange={set('tipoEntrega')}>
            <option value="RETIRO_EN_TIENDA">Retiro en tienda</option>
            <option value="DESPACHO">Despacho</option>
          </select>
          {form.tipoEntrega === 'DESPACHO' && (
            <>
              <label>Dirección de entrega</label>
              <input value={form.direccionEntrega} onChange={set('direccionEntrega')} maxLength={300} />
              <label>Comuna (opcional)</label>
              <input value={form.comunaEntrega} onChange={set('comunaEntrega')} maxLength={80} />
              <label>Región (opcional)</label>
              <input value={form.regionEntrega} onChange={set('regionEntrega')} maxLength={80} />
            </>
          )}
          <label>Comentarios (opcional)</label>
          <textarea value={form.comentarios} onChange={set('comentarios')} maxLength={500} />
          <button type="submit" disabled={enviando}>{enviando ? 'Confirmando...' : 'Confirmar compra'}</button>
          {msg.texto && <p className={msg.ok ? 'msg ok' : 'msg'}>{msg.texto}</p>}
        </form>
      )}
    </>
  )
}

export default Carrito
