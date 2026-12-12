import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../AuthContext'
import AuthLayout from './AuthLayout'
import GoogleButton from './GoogleButton'

const OAUTH_ERRORS = {
  google_failed: 'Google sign-in did not complete. Try again.',
  google_email_unverified: 'Your Google email is not verified, so we cannot sign you in with it.',
}

export default function Login() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [form, setForm] = useState({ email: '', password: '' })
  const [error, setError] = useState(OAUTH_ERRORS[params.get('error')] || '')
  const [googleAccount, setGoogleAccount] = useState(false)
  const [busy, setBusy] = useState(false)

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError('')
    setGoogleAccount(false)
    try {
      const u = await login(form.email, form.password)
      // the backend decides the role; the frontend only chooses where to land
      navigate(u.role === 'ADMIN' ? '/admin' : '/dashboard', { replace: true })
    } catch (err) {
      setError(err.message)
      setGoogleAccount(err.code === 'GOOGLE_ACCOUNT')
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Log in" subtitle="Pick up where you left off.">
      <GoogleButton />
      <div className="or"><span>or use your email</span></div>

      <form onSubmit={submit}>
        <label>Email
          <input type="email" required autoComplete="email" value={form.email} onChange={set('email')} />
        </label>
        <label>Password
          <input type="password" required autoComplete="current-password" value={form.password} onChange={set('password')} />
        </label>

        {error && <p className="error" role="alert">{error}</p>}
        {googleAccount && (
          <p className="hint">Use the “Continue with Google” button above. Password reset by email is coming next.</p>
        )}

        <button className="btn primary" disabled={busy}>{busy ? 'Logging in…' : 'Log in'}</button>
      </form>

      <p className="switch">New here? <Link to="/signup">Create an account</Link></p>
    </AuthLayout>
  )
}
