import { Link } from 'react-router-dom'

function DetalleUsuarioAdmin() {
  return (
    <>
      <h1>Detalle de usuario</h1>
      <p className="msg">La vista de detalle de usuario no está disponible porque el backend no expone un endpoint de detalle de usuarios.</p>
      <p><Link className="btn" to="/admin/usuarios">Volver</Link></p>
    </>
  )
}

export default DetalleUsuarioAdmin
