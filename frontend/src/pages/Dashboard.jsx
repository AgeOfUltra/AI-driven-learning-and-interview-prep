import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../AuthContext'

export default function Dashboard() {
  const { user, logout, reset } = useAuth()
  const navigate = useNavigate()
  const [topics, setTopics] = useState(null)

  useEffect(() => {
    api('/topics')
      .then(setTopics)
      .catch((err) => {
        if (err.status === 401) { reset(); navigate('/error?code=401', { replace: true }) }
        else setTopics([])
      })
  }, [])

  async function onLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  return (
    <main className="dash">
      <header>
        <span className="brand dark">PrepNotes</span>
        <div className="actions">
          {user.role === 'ADMIN' && <Link className="btn ghost" to="/admin">Upload notes</Link>}
          <button className="btn ghost" onClick={onLogout}>Log out</button>
        </div>
      </header>

      <h1>Welcome, {user.name}</h1>
      <p className="sub">Signed in as {user.email} ({user.role.toLowerCase()}).</p>

      <h2>Topics</h2>
      {topics === null && <p className="sub">Loading topics…</p>}
      {topics?.length === 0 && <p className="sub">No topics yet. An admin can upload markdown notes.</p>}
      <ul className="topic-list">
        {topics?.map((t) => (
          <li key={t.slug}>
            <Link to={`/topics/${t.slug}`}><strong>{t.title}</strong></Link>
            <span className="meta">
              {t.sectionCount} sections{t.difficulty ? `, ${t.difficulty}` : ''}
            </span>
            <span>{t.tags.map((tag) => <span className="tag" key={tag}>{tag}</span>)}</span>
          </li>
        ))}
      </ul>
    </main>
  )
}
