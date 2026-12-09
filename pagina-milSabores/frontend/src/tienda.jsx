import { useEffect, useMemo, useState } from 'react'
import { TiendaCtx } from './contexto'
import { api, mensajeError, mensajeErrorInicioSesion, mensajeErrorRegistro } from './services/api'
import { useAuth } from './contextoAuth'
import {
  PRODUCTOS_INICIALES,
  esProductoDeFerreteria,
  guardar,
  leer,
} from './datos'

const normalizarProducto = (p) => ({
  ...p,
  imagenUrl: p.imagenUrl || p.img || '',
  critico: p.stockCritico ?? p.critico ?? 0,
})

const productosValidos = (lista) => (Array.isArray(lista) ? lista : [])
  .filter(esProductoDeFerreteria)
  .map(normalizarProducto)

const productosIniciales = () => {
  const guardados = leer('productos', PRODUCTOS_INICIALES)
  const validos = productosValidos(guardados)
  if (validos.length || (Array.isArray(guardados) && guardados.length === 0)) return validos
  return productosValidos(PRODUCTOS_INICIALES)
}

export function TiendaProvider({ children }) {
  const [productos, setProductos] = useState(productosIniciales)
  const [carrito, setCarrito] = useState(() => leer('carrito', []))
  const auth = useAuth()

  const sesion = auth?.usuario
    ? {
        id: auth.usuario.username === 'admin' ? 1 : 2,
        nombre: auth.usuario.nombre,
        username: auth.usuario.username,
        rol: auth.esAdmin ? 'Administrador' : 'Cliente',
        authorities: auth.usuario.authorities,
      }
    : null

  useEffect(() => guardar('productos', productos), [productos])
  useEffect(() => guardar('carrito', carrito), [carrito])

  useEffect(() => {
    let activo = true
    api.listarProductos()
      .then((datos) => {
        const validos = productosValidos(datos)
        if (activo && validos.length) setProductos(validos)
      })
      .catch(() => {})
    return () => {
      activo = false
    }
  }, [])

  const cantidadCarrito = useMemo(
    () => carrito.reduce((a, x) => a + x.cantidad, 0),
    [carrito],
  )

  const agregarAlCarrito = (id) => {
    const p = productos.find((x) => x.id === id)
    const cantidadActual = carrito.find((x) => x.id === id)?.cantidad || 0
    if (!p || cantidadActual >= p.stock) {
      alert('No hay mÃƒÆ’Ã‚Â¡s stock disponible de este producto')
      return false
    }
    setCarrito((c) => {
      const x = c.find((y) => y.id === id)
      return x ? c.map((y) => (y.id === id ? { ...y, cantidad: y.cantidad + 1 } : y)) : [...c, { id, cantidad: 1 }]
    })
    alert('Producto agregado al carrito')
    return true
  }

  const quitarDelCarrito = (id) => setCarrito((c) => c.filter((x) => x.id !== id))

  const cambiarCantidad = (id, delta) => {
    const p = productos.find((x) => x.id === id)
    const linea = carrito.find((x) => x.id === id)
    if (!linea) return
    if (delta > 0 && p && linea.cantidad + delta > p.stock) {
      alert('No hay mÃƒÆ’Ã‚Â¡s stock disponible de este producto')
      return
    }
    setCarrito((c) =>
      c.map((x) => (x.id === id ? { ...x, cantidad: Math.max(1, x.cantidad + delta) } : x)),
    )
  }

  const cargarProductos = async () => {
    try {
      const datos = await api.listarProductos()
      const validos = productosValidos(datos)
      if (validos.length) setProductos(validos)
      return { ok: true, productos: validos }
    } catch (error) {
      return { ok: false, error: mensajeError(error) }
    }
  }

  const confirmarCompra = async (datosCheckout) => {
    if (!carrito.length) return { ok: false, error: 'El carrito estÃƒÆ’Ã‚Â¡ vacÃƒÆ’Ã‚Â­o.' }

    const items = carrito.map((item) => ({
      productoId: item.id,
      cantidad: item.cantidad,
    }))

    try {
      const orden = await api.crearOrden({
        nombreContacto: datosCheckout.nombreContacto,
        telefonoContacto: datosCheckout.telefonoContacto,
        correoContacto: datosCheckout.correoContacto || null,
        tipoEntrega: datosCheckout.tipoEntrega,
        direccionEntrega: datosCheckout.direccionEntrega || null,
        comunaEntrega: datosCheckout.comunaEntrega || null,
        regionEntrega: datosCheckout.regionEntrega || null,
        comentarios: datosCheckout.comentarios || null,
        items,
      })
      setCarrito([])
      await cargarProductos()
      return { ok: true, orden }
    } catch (error) {
      return { ok: false, error: mensajeError(error) }
    }
  }

  const iniciarSesion = (identificador, password) => {
    if (auth) {
      return auth.login(identificador, password).then((u) => {
        const sesion = {
          id: u.username === 'admin' ? 1 : 2,
          nombre: u.nombre,
          username: u.username,
          rol: u.authorities.includes('ROLE_ADMIN') ? 'Administrador' : 'Cliente',
          authorities: u.authorities,
        }
        return { ok: true, usuario: sesion }
      }).catch((error) => ({ ok: false, error: mensajeErrorInicioSesion(error) }))
    }
    return { ok: false, error: 'No fue posible iniciar sesiÃ³n.' }
  }

  const cerrarSesion = () => {
    if (auth) auth.logout()
  }

  const guardarProducto = async (datos, { esEdicion = false } = {}) => {
    const stockCritico = datos.critico === '' || datos.stockCritico === ''
      ? null
      : datos.critico ?? datos.stockCritico ?? null
    const cuerpo = {
      codigo: datos.codigo,
      nombre: datos.nombre,
      descripcion: datos.descripcion,
      precio: datos.precio,
      stock: datos.stock,
      stockCritico,
      categoria: datos.categoria,
      imagenUrl: datos.imagenUrl,
    }

    try {
      const guardado = esEdicion
        ? await api.actualizarProducto(datos.id, cuerpo)
        : await api.crearProducto(cuerpo)

      if (!guardado?.id) {
        return { ok: false, error: 'El servidor no devolviÃƒÆ’Ã‚Â³ el producto guardado.' }
      }

      const producto = normalizarProducto(guardado)
      setProductos((ps) => (
        esEdicion
          ? ps.map((p) => (p.id === datos.id ? producto : p))
          : [...ps, producto]
      ))
      return { ok: true, producto }
    } catch (error) {
      return { ok: false, error: mensajeError(error) }
    }
  }

  const eliminarProducto = async (id) => {
    try {
      await api.eliminarProducto(id)
      setProductos((ps) => ps.filter((x) => x.id !== id))
      return { ok: true }
    } catch (error) {
      return { ok: false, error: mensajeError(error) }
    }
  }



  return (
    <TiendaCtx.Provider
      value={{
        productos,
        carrito,
        sesion,
        cantidadCarrito,
        agregarAlCarrito,
        quitarDelCarrito,
        cambiarCantidad,
        confirmarCompra,
        cargarProductos,
        iniciarSesion,
        cerrarSesion,
        guardarProducto,
        eliminarProducto,
      }}
    >
      {children}
    </TiendaCtx.Provider>
  )
}
