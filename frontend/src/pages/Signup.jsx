import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../AuthContext'
import AuthLayout from './AuthLayout'
import GoogleButton from './GoogleButton'

export default function Signup() {
  const { signup } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [error, setError] = useState('')
  const [googleAccount, setGoogleAccount] = useState(false)
  const [busy, setBusy] = useState(false)

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError('')
    setGoogleAccount(false)
    try {
      await signup(form.name, form.email, form.password)
      navigate('/login', { replace: true })           // after signup, go log in
    } catch (err) {
      setError(err.message)
      setGoogleAccount(err.code === 'GOOGLE_ACCOUNT')
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthLayout title="Create your account" subtitle="Free to read. Sign in to ask questions and practise interviews.">
      <GoogleButton label="Sign up with Google" />
      <div className="or"><span>or use your email</span></div>

      <form onSubmit={submit}>
        <label>Name
          <input required maxLength={100} autoComplete="name" value={form.name} onChange={set('name')} />
        </label>
        <label>Email
          <input type="email" required autoComplete="email" value={form.email} onChange={set('email')} />
        </label>
        <label>Password
          <input type="password" required minLength={8} maxLength={72} autoComplete="new-password"
                 value={form.password} onChange={set('password')} />
          <small>At least 8 characters.</small>
        </label>

        {error && <p className="error" role="alert">{error}</p>}
        {googleAccount && <p className="hint">Use the “Sign up with Google” button above to sign in.</p>}

        <button className="btn primary" disabled={busy}>{busy ? 'Creating…' : 'Create account'}</button>
      </form>

      <p className="switch">Already registered? <Link to="/login">Log in</Link></p>
    </AuthLayout>
  )
}
