import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import { streamChat } from '../api'
import { useAuth } from '../AuthContext'

const SUGGESTIONS = [
  'Summarize this topic in 5 bullet points',
  'Explain the key ideas as if I am new to this',
  'What are common interview questions on this?',
]

// wide tables scroll inside their own box instead of spilling under the chat panel
const markdownComponents = {
  table: ({ node, ...props }) => <div className="table-scroll"><table {...props} /></div>,
}

function Sources({ sources }) {
  if (!sources?.length) return null
  return (
      <ul className="sources">
        {sources.map((s) => (
            <li key={s.id}>
              <span className={`marker ${s.kind}`}>{s.id}</span>
              {s.kind === 'note' ? (
                  <a href={`/topics/${s.slug}#section-${s.section}`}>{s.title}</a>
              ) : /^https?:\/\//.test(s.url || '') ? (
                  <a href={s.url} target="_blank" rel="noreferrer noopener">{s.title}</a>
              ) : (
                  <span>{s.title}</span>
              )}
            </li>
        ))}
      </ul>
  )
}

export default function ChatPanel({ topic, open, onClose }) {
  const navigate = useNavigate()
  const { reset } = useAuth()
  const [messages, setMessages] = useState([])   // { role, content, sources, notice, error, streaming }
  const [input, setInput] = useState('')
  const [useWeb, setUseWeb] = useState(true)
  const [busy, setBusy] = useState(false)
  const abortRef = useRef(null)
  const endRef = useRef(null)

  // a new topic starts a new conversation
  useEffect(() => {
    setMessages([])
    return () => abortRef.current?.abort()
  }, [topic.slug])

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages])

  async function send(text) {
    const question = text.trim()
    if (!question || busy) return

    const history = messages
        .filter((m) => !m.error && m.content)
        .slice(-6)
        .map((m) => ({ role: m.role, content: m.content.slice(0, 3900) }))

    setMessages((ms) => [...ms, { role: 'user', content: question }, { role: 'assistant', content: '', streaming: true }])
    setInput('')
    setBusy(true)
    const controller = new AbortController()
    abortRef.current = controller

    // update the assistant message that is currently being written (always the last one)
    const patch = (fn) =>
        setMessages((ms) => {
          if (ms.length === 0) return ms
          const copy = ms.slice()
          copy[copy.length - 1] = fn(copy[copy.length - 1])
          return copy
        })

    try {
      await streamChat(
          { message: question, topicSlug: topic.slug, webSearch: useWeb, history },
          (ev) => {
            if (ev.type === 'sources') patch((m) => ({ ...m, sources: ev.sources || [] }))
            else if (ev.type === 'notice') patch((m) => ({ ...m, notice: ev.text }))
            else if (ev.type === 'token') patch((m) => ({ ...m, content: m.content + ev.text }))
            else if (ev.type === 'error') patch((m) => ({ ...m, error: ev.text }))
          },
          controller.signal,
      )
    } catch (err) {
      if (err.name === 'AbortError') return
      if (err.status === 401) { reset(); navigate('/error?code=401', { replace: true }); return }
      patch((m) => ({ ...m, error: err.message || 'Could not reach the assistant.' }))
    } finally {
      patch((m) => ({ ...m, streaming: false }))
      setBusy(false)
    }
  }

  function onKeyDown(e) {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault()
      send(input)
    }
  }

  return (
      <aside className={`chat-panel ${open ? 'open' : ''}`} aria-label="Ask the notes">
        <header className="chat-head">
          <div>
            <strong>Ask the notes</strong>
            <small>Answers use “{topic.title}” and other notes{useWeb ? ', plus the web' : ''}.</small>
          </div>
          <button className="btn ghost chat-close" onClick={onClose} aria-label="Close chat">✕</button>
        </header>

        <div className="chat-body">
          {messages.length === 0 && (
              <div className="chat-empty">
                <p>Ask anything about this topic.</p>
                {SUGGESTIONS.map((s) => (
                    <button key={s} className="chip" onClick={() => send(s)} disabled={busy}>{s}</button>
                ))}
              </div>
          )}

          {messages.map((m, i) => (
              <div key={i} className={`msg ${m.role}`}>
                {m.role === 'user' ? (
                    <p>{m.content}</p>
                ) : (
                    <>
                      {m.notice && <p className="notice">{m.notice}</p>}
                      {m.content ? (
                          <div className="prose chat-prose">
                            <ReactMarkdown remarkPlugins={[remarkGfm]} components={markdownComponents}>{m.content}</ReactMarkdown>
                          </div>
                      ) : (
                          m.streaming && !m.error && <p className="thinking">Searching the notes{useWeb ? ' and the web' : ''}…</p>
                      )}
                      {m.error && <p className="error">{m.error}</p>}
                      <Sources sources={m.sources} />
                    </>
                )}
              </div>
          ))}
          <div ref={endRef} />
        </div>

        <div className="chat-input">
          <label className="web-toggle">
            <input type="checkbox" checked={useWeb} onChange={(e) => setUseWeb(e.target.checked)} />
            Include web search
          </label>
          <div className="row">
          <textarea
              rows={2}
              maxLength={2000}
              placeholder="Ask a question…"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={onKeyDown}
          />
            <button className="btn primary" onClick={() => send(input)} disabled={busy || !input.trim()}>
              {busy ? '…' : 'Send'}
            </button>
          </div>
        </div>
      </aside>
  )
}