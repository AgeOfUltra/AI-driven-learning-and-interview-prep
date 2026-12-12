import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../AuthContext'

const MESSAGES = {
  401: { title: 'Please log in', text: 'You need to be logged in to open this page.' },
  403: { title: 'Admins only', text: 'Your account does not have permission to open this page.' },
  404: { title: 'Page not found', text: 'This page does not exist or was moved.' },
}

export default function ErrorPage() {
  const [params] = useSearchParams()
  const { user } = useAuth()
  const code = params.get('code')
  const msg = MESSAGES[code] || { title: 'Something went wrong', text: 'Try again in a moment.' }

  return (
    <main className="error-page">
      <p className="code">{MESSAGES[code] ? code : 'Error'}</p>
      <h1>{msg.title}</h1>
      <p className="sub">{msg.text}</p>
      {user ? (
        <Link className="btn primary" to={user.role === 'ADMIN' ? '/admin' : '/dashboard'}>Back to my page</Link>
      ) : (
        <Link className="btn primary" to="/login">Go to log in</Link>
      )}
    </main>
  )
}
