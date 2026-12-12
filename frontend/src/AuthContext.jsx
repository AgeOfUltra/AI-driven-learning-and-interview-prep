import { createContext, useContext, useEffect, useState } from 'react'
import { api } from './api'

const AuthContext = createContext(null)
export const useAuth = () => useContext(AuthContext)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  // true right after the user pressed "Log out". The route guards use it to go to /login
  // instead of the "please log in" error page that is meant for people who were never logged in.
  const [loggedOut, setLoggedOut] = useState(false)

  // On first load, ask the backend who we are (the cookie decides).
  useEffect(() => {
    api('/auth/me')
      .then(setUser)
      .catch(() => setUser(null))
      .finally(() => setLoading(false))
  }, [])

  const login = async (email, password) => {
    const u = await api('/auth/login', { method: 'POST', body: { email, password } })
    setLoggedOut(false)
    setUser(u)
    return u
  }

  const signup = (name, email, password) =>
    api('/auth/signup', { method: 'POST', body: { name, email, password } })

  const logout = async () => {
    try {
      await api('/auth/logout', { method: 'POST' })
    } catch {
      // even if the call fails, forget the session locally
    }
    setLoggedOut(true)   // both updates are batched into one render
    setUser(null)
  }

  // Forget the local session (used when the API says our cookie is no longer valid).
  const reset = () => setUser(null)
  const ackLogout = () => setLoggedOut(false)

  return (
    <AuthContext.Provider value={{ user, loading, loggedOut, login, signup, logout, reset, ackLogout }}>
      {children}
    </AuthContext.Provider>
  )
}
