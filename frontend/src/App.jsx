import { useEffect } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './AuthContext'
import Login from './pages/Login'
import Signup from './pages/Signup'
import Dashboard from './pages/Dashboard'
import Admin from './pages/Admin'
import Topic from './pages/Topic'
import ErrorPage from './pages/ErrorPage'

// Where to send someone who has no session:
// - pressed "Log out" a moment ago -> the login page
// - never logged in (or the session expired) -> the 401 error page
function noSession(loggedOut) {
  return <Navigate to={loggedOut ? '/login' : '/error?code=401'} replace />
}

// Any page after login
function Protected({ children }) {
  const { user, loading, loggedOut } = useAuth()
  if (loading) return <p className="status">Loading…</p>
  return user ? children : noSession(loggedOut)
}

// Admin pages: no session -> 401, logged in as viewer -> 403
function AdminOnly({ children }) {
  const { user, loading, loggedOut } = useAuth()
  if (loading) return <p className="status">Loading…</p>
  if (!user) return noSession(loggedOut)
  if (user.role !== 'ADMIN') return <Navigate to="/error?code=403" replace />
  return children
}

function GuestOnly({ children }) {
  const { user, loading, ackLogout } = useAuth()
  // once the login/signup page is showing, the "just logged out" flag has done its job
  useEffect(() => { if (!loading && !user) ackLogout() }, [loading, user])
  if (loading) return <p className="status">Loading…</p>
  if (!user) return children
  return <Navigate to={user.role === 'ADMIN' ? '/admin' : '/dashboard'} replace />
}

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/login" replace />} />
      <Route path="/login" element={<GuestOnly><Login /></GuestOnly>} />
      <Route path="/signup" element={<GuestOnly><Signup /></GuestOnly>} />
      <Route path="/dashboard" element={<Protected><Dashboard /></Protected>} />
      <Route path="/topics/:slug" element={<Protected><Topic /></Protected>} />
      <Route path="/admin" element={<AdminOnly><Admin /></AdminOnly>} />
      <Route path="/error" element={<ErrorPage />} />
      <Route path="*" element={<Navigate to="/error?code=404" replace />} />
    </Routes>
  )
}
