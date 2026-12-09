import { Navigate } from 'react-router-dom'
import { useAuth } from '../contextoAuth'

function RutaAutenticada({ children }) {
  const auth = useAuth()
  if (auth?.cargando) return null
  if (!auth?.autenticado) return <Navigate to="/login" replace />
  return children
}

export default RutaAutenticada
