import { describe, it, expect, beforeEach, vi } from 'vitest'
import { renderHook, act, waitFor } from '@testing-library/react'
import { TiendaProvider } from './tienda'
import { useTienda } from './useTienda'
import { AuthProvider } from './AuthContext'

const respuesta = (cuerpo, status = 200) =>
  Promise.resolve({ status, ok: status >= 200 && status < 300, json: () => Promise.resolve(cuerpo) })

const envoltorio = ({ children }) => <AuthProvider><TiendaProvider>{children}</TiendaProvider></AuthProvider>

const usarTienda = () => renderHook(() => useTienda(), { wrapper: envoltorio })

function mockFetchLogin() {
  vi.stubGlobal('fetch', vi.fn((url, opts = {}) => {
    const ruta = String(url)
    if (ruta.endsWith('/auth/login')) {
      const body = JSON.parse(opts.body || '{}')
      if (body.username === 'admin' && body.password === 'Admin123!') {
        return respuesta({ token: 't-admin', username: 'admin', nombre: 'Administrador', authorities: ['ROLE_ADMIN'] })
      }
      if (body.username === 'user' && body.password === 'User123!') {
        return respuesta({ token: 't-user', username: 'user', nombre: 'Usuario', authorities: ['ROLE_USER'] })
      }
      return respuesta({ message: 'bad' }, 401)
    }
    if (ruta.endsWith('/auth/me')) {
      const auth = opts.headers?.get?.('Authorization') || opts.headers?.Authorization || ''
      if (String(auth).includes('t-admin')) return respuesta({ username: 'admin', nombre: 'Administrador', authorities: ['ROLE_ADMIN'] })
      return respuesta({ username: 'user', nombre: 'Usuario', authorities: ['ROLE_USER'] })
    }
    if (ruta.includes('/api/productos')) return respuesta([])
    return respuesta({})
  }))
}

describe('TiendaProvider y useTienda', () => {
  beforeEach(() => {
    localStorage.clear()
    sessionStorage.clear()
    vi.stubGlobal('fetch', vi.fn((url) => {
      if (String(url).includes('/api/productos')) return respuesta([])
      return respuesta({})
    }))
  })

  it('parte con el carrito vacio', () => {
    const { result } = usarTienda()
    expect(result.current.cantidadCarrito).toBe(0)
  })

  it('agrega una herramienta al carrito y aumenta la cantidad', () => {
    const { result } = usarTienda()
    act(() => result.current.agregarAlCarrito(1))
    act(() => result.current.agregarAlCarrito(1))
    expect(result.current.cantidadCarrito).toBe(2)
  })

  it('quita una herramienta del carrito', () => {
    const { result } = usarTienda()
    act(() => result.current.agregarAlCarrito(2))
    act(() => result.current.quitarDelCarrito(2))
    expect(result.current.cantidadCarrito).toBe(0)
  })

  it('inicia sesion con credenciales de administrador', async () => {
    mockFetchLogin()
    const { result } = usarTienda()
    let respuestaLogin
    await act(async () => { respuestaLogin = await result.current.iniciarSesion('admin', 'Admin123!') })
    expect(respuestaLogin.ok).toBe(true)
    await waitFor(() => expect(result.current.sesion?.rol).toBe('Administrador'))
    expect(result.current.sesion.authorities).toContain('ROLE_ADMIN')
  })

  it('inicia sesion con credenciales de usuario', async () => {
    mockFetchLogin()
    const { result } = usarTienda()
    let respuestaLogin
    await act(async () => { respuestaLogin = await result.current.iniciarSesion('user', 'User123!') })
    expect(respuestaLogin.ok).toBe(true)
    await waitFor(() => expect(result.current.sesion?.authorities).toContain('ROLE_USER'))
  })

  it('rechaza credenciales incorrectas', async () => {
    mockFetchLogin()
    const { result } = usarTienda()
    let respuestaLogin
    await act(async () => { respuestaLogin = await result.current.iniciarSesion('admin', 'mala') })
    expect(respuestaLogin.ok).toBe(false)
    expect(result.current.sesion).toBeNull()
  })

  it('muestra el mensaje de sesión cuando una petición protegida responde 401', async () => {
    vi.stubGlobal('fetch', vi.fn(() => Promise.resolve({
      status: 401,
      ok: false,
      json: () => Promise.resolve({ message: 'Token ausente, invǭlido o expirado.', status: 401 }),
    })))

    const { result } = usarTienda()
    let respuesta
    await act(async () => {
      respuesta = await result.current.guardarProducto({
        codigo: 'TEST-401',
        nombre: 'Producto de prueba',
        descripcion: 'Prueba',
        precio: 1000,
        stock: 1,
        stockCritico: 0,
        categoria: 'Herramientas Manuales',
        imagenUrl: '',
      })
    })

    expect(respuesta.ok).toBe(false)
    expect(respuesta.error).toBe('Tu sesión no es válida o ha expirado. Vuelve a iniciar sesión.')
  })

  it('guarda los productos en localStorage', () => {
    usarTienda()
    const guardados = JSON.parse(localStorage.getItem('productos'))
    expect(guardados.length).toBeGreaterThan(0)
  })

  it('descarta productos de pastelería guardados por una versión anterior', () => {
    localStorage.setItem('productos', JSON.stringify([
      { id: 99, nombre: 'Torta de chocolate', descripcion: 'Pastel con crema', categoria: 'Tortas', imagenUrl: '/torta-chocolate.jpg' },
    ]))
    const { result } = usarTienda()
    expect(result.current.productos.some((p) => /torta|pastel|chocolate/i.test(p.nombre))).toBe(false)
    expect(result.current.productos.length).toBeGreaterThanOrEqual(12)
  })

  it('no permite agregar más unidades que el stock disponible', () => {
    const { result } = usarTienda()
    const taladro = result.current.productos.find((p) => p.id === 2)
    for (let i = 0; i < taladro.stock + 1; i++) act(() => result.current.agregarAlCarrito(2))
    expect(result.current.cantidadCarrito).toBe(taladro.stock)
    expect(result.current.carrito.find((x) => x.id === 2).cantidad).toBe(taladro.stock)
  })

  it('aumentar la cantidad respeta el stock disponible', () => {
    const { result } = usarTienda()
    const taladro = result.current.productos.find((p) => p.id === 2)
    act(() => result.current.agregarAlCarrito(2))
    for (let i = 0; i < 10; i++) act(() => result.current.cambiarCantidad(2, 1))
    expect(result.current.carrito.find((x) => x.id === 2).cantidad).toBe(taladro.stock)
  })

  it('confirmarCompra llama al backend, limpia carrito solo en éxito y refresca productos', async () => {
    const orden = {
      id: 10, numero: 'MS-20261208-000010', estado: 'RECIBIDA', total: 25980,
      tipoEntrega: 'RETIRO_EN_TIENDA', fechaCreacion: '2026-12-08T10:00:00',
      nombreContacto: 'Ana', telefonoContacto: '123', correoContacto: null,
      direccionEntrega: null, comunaEntrega: null, regionEntrega: null, comentarios: null,
      items: [{ productoId: 1, codigoProducto: 'HM-001', nombreProducto: 'Martillo', cantidad: 2, precioUnitario: 12990, subtotal: 25980 }],
    }
    const productosActualizados = [{ id: 1, codigo: 'HM-001', nombre: 'Martillo de acero 20 oz', descripcion: 'd', precio: 12990, stock: 10, stockCritico: 3, categoria: 'Herramientas Manuales', imagenUrl: '' }]
    const fetchMock = vi.fn((url, opciones = {}) => {
      const ruta = String(url).replace('http://localhost:8080', '')
      const metodo = (opciones.method || 'GET').toUpperCase()
      if (ruta === '/api/productos' && metodo === 'GET') return Promise.resolve({ ok: true, status: 200, json: async () => productosActualizados })
      if (ruta === '/api/ordenes' && metodo === 'POST') return Promise.resolve({ ok: true, status: 201, json: async () => orden })
      return Promise.reject(new Error(`Sin mock ${metodo} ${ruta}`))
    })
    vi.stubGlobal('fetch', fetchMock)
    localStorage.setItem('jwt', 'token-test')

    const { result } = usarTienda()
    act(() => result.current.agregarAlCarrito(1))
    act(() => result.current.agregarAlCarrito(1))

    let respuesta
    await act(async () => {
      respuesta = await result.current.confirmarCompra({
        nombreContacto: 'Ana', telefonoContacto: '123', correoContacto: '',
        tipoEntrega: 'RETIRO_EN_TIENDA', direccionEntrega: '', comunaEntrega: '', regionEntrega: '', comentarios: '',
      })
    })

    expect(respuesta.ok).toBe(true)
    expect(respuesta.orden.numero).toBe('MS-20261208-000010')
    expect(result.current.cantidadCarrito).toBe(0)
    expect(JSON.parse(localStorage.getItem('carrito'))).toEqual([])
    const post = fetchMock.mock.calls.find(([, o]) => o?.method === 'POST' && String(o?.body || '').includes('productoId'))
    expect(post).toBeTruthy()
    const body = JSON.parse(post[1].body)
    expect(body.items).toEqual([{ productoId: 1, cantidad: 2 }])
    expect(body).not.toHaveProperty('total')
    expect(body).not.toHaveProperty('precio')
  })

  it('confirmarCompra no limpia carrito si el backend falla', async () => {
    const fetchMock = vi.fn((url, opciones = {}) => {
      const ruta = String(url).replace('http://localhost:8080', '')
      const metodo = (opciones.method || 'GET').toUpperCase()
      if (ruta === '/api/productos' && metodo === 'GET') return Promise.resolve({ ok: true, status: 200, json: async () => [] })
      if (ruta === '/api/ordenes' && metodo === 'POST') return Promise.resolve({ ok: false, status: 400, json: async () => ({ message: 'Stock insuficiente para el producto Martillo.' }) })
      return Promise.reject(new Error(`Sin mock ${metodo} ${ruta}`))
    })
    vi.stubGlobal('fetch', fetchMock)
    localStorage.setItem('jwt', 'token-test')

    const { result } = usarTienda()
    act(() => result.current.agregarAlCarrito(1))
    let respuesta
    await act(async () => {
      respuesta = await result.current.confirmarCompra({
        nombreContacto: 'Ana', telefonoContacto: '123', tipoEntrega: 'RETIRO_EN_TIENDA',
      })
    })

    expect(respuesta.ok).toBe(false)
    expect(respuesta.error).toContain('Stock insuficiente')
    expect(result.current.cantidadCarrito).toBe(1)
  })
})
