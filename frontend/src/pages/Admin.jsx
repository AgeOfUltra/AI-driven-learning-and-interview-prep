import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../AuthContext'

const EXAMPLE = `---
title: Terraform Basics
tags: [terraform, iac]
difficulty: beginner
---
# Terraform Basics
Intro text...

## State
Remote state is stored in a backend.`

export default function Admin() {
  const { user, logout, reset } = useAuth()
  const navigate = useNavigate()
  const fileInput = useRef(null)
  const [topics, setTopics] = useState([])
  const [file, setFile] = useState(null)
  const [busy, setBusy] = useState(false)
  const [msg, setMsg] = useState(null) // { ok: boolean, text: string }

  // 401 -> session ended, 403 -> not an admin: both go to the error page
  function fail(err) {
    if (err.status === 401) { reset(); navigate('/error?code=401', { replace: true }); return }
    if (err.status === 403) { navigate('/error?code=403', { replace: true }); return }
    setMsg({ ok: false, text: err.message })
  }

  const load = () =>
    api('/admin/topics')
      .then((d) => setTopics(Array.isArray(d) ? d : []))
      .catch(fail)
  useEffect(() => { load() }, [])

  async function upload(e) {
    e.preventDefault()
    if (!file) return
    setBusy(true)
    setMsg(null)
    try {
      const form = new FormData()
      form.append('file', file)
      const r = await api('/admin/topics', { method: 'POST', form })
      setMsg({
        ok: true,
        text:
          (r.created
            ? `Saved “${r.title}” with ${r.sections} sections.`
            : `Updated “${r.title}” to version ${r.version} (${r.sections} sections).`) +
          (r.indexed
            ? ' The AI search index is up to date.'
            : ' The AI search index could not be updated. Use “Re-index all” once the embedding model works.'),
      })
      setFile(null)
      if (fileInput.current) fileInput.current.value = ''
      load()
    } catch (err) {
      fail(err)
    } finally {
      setBusy(false)
    }
  }

  async function remove(t) {
    if (!window.confirm(`Delete “${t.title}” and all its sections?`)) return
    try {
      await api(`/admin/topics/${t.slug}`, { method: 'DELETE' })
      setMsg({ ok: true, text: `Deleted “${t.title}”.` })
      load()
    } catch (err) {
      fail(err)
    }
  }

  async function reindexAll() {
    setBusy(true)
    setMsg(null)
    try {
      const r = await api('/admin/topics/reindex', { method: 'POST' })
      setMsg({
        ok: r.failed === 0,
        text: r.failed === 0
          ? `Re-indexed ${r.topics} topics.`
          : `Re-indexed ${r.topics - r.failed} of ${r.topics} topics. ${r.failed} failed, check the server log.`,
      })
    } catch (err) {
      fail(err)
    } finally {
      setBusy(false)
    }
  }

  async function onLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  return (
    <main className="dash wide">
      <header>
        <span className="brand dark">PrepNotes</span>
        <div className="actions">
          <Link className="btn ghost" to="/dashboard">Reader view</Link>
          <button className="btn ghost" onClick={onLogout}>Log out</button>
        </div>
      </header>

      <h1>Upload notes</h1>
      <p className="sub">Signed in as {user.email}. Upload a markdown file to create a topic, or upload the same title again to replace it.</p>

      <form className="upload" onSubmit={upload}>
        <input ref={fileInput} type="file" accept=".md,.markdown,text/markdown"
               onChange={(e) => setFile(e.target.files[0] || null)} />
        <button className="btn primary" disabled={!file || busy}>{busy ? 'Uploading…' : 'Upload and save'}</button>
      </form>

      {msg && <p className={msg.ok ? 'ok' : 'error'} role="status">{msg.text}</p>}

      <details className="format">
        <summary>File format</summary>
        <pre className="note light">{EXAMPLE}</pre>
        <p className="sub">Sections start at <code>#</code>, <code>##</code> and <code>###</code> headings. Lines starting with <code>#</code> inside code blocks are ignored. Maximum size is 1 MB.</p>
      </details>

      <div className="topics-head">
        <h2>Topics</h2>
        <button className="btn ghost" onClick={reindexAll} disabled={busy || topics.length === 0}>Re-index all</button>
      </div>
      {topics.length === 0 ? (
        <p className="sub">Nothing uploaded yet.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Title</th><th>Tags</th><th>Level</th><th>Sections</th><th>Version</th><th>Updated</th><th></th></tr>
            </thead>
            <tbody>
              {topics.map((t) => (
                <tr key={t.slug}>
                  <td><strong>{t.title}</strong><br /><small>{t.slug}</small></td>
                  <td>{t.tags.map((tag) => <span className="tag" key={tag}>{tag}</span>)}</td>
                  <td>{t.difficulty || '–'}</td>
                  <td>{t.sectionCount}</td>
                  <td>{t.version}</td>
                  <td>{new Date(t.updatedAt).toLocaleString()}</td>
                  <td><button className="btn ghost danger" onClick={() => remove(t)}>Delete</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  )
}
