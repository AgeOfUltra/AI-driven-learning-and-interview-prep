import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import { api } from '../api'
import { useAuth } from '../AuthContext'
import ChatPanel from '../components/ChatPanel'

// wide tables scroll inside their own box instead of spilling under the chat panel
const markdownComponents = {
    table: ({ node, ...props }) => <div className="table-scroll"><table {...props} /></div>,
}

// react-markdown does not render raw HTML by default, and it strips javascript: links,
// so uploaded notes cannot inject scripts into the page.
export default function Topic() {
    const { slug } = useParams()
    const { reset } = useAuth()
    const navigate = useNavigate()
    const [topic, setTopic] = useState(null)
    const [error, setError] = useState('')
    const [chatOpen, setChatOpen] = useState(
        () => window.matchMedia('(min-width: 1101px)').matches,   // open on wide screens, closed on small ones
    )

    useEffect(() => {
        setTopic(null)
        setError('')
        api(`/topics/${encodeURIComponent(slug)}`)
            .then(setTopic)
            .catch((err) => {
                if (err.status === 401) { reset(); navigate('/error?code=401', { replace: true }) }
                else if (err.status === 404) navigate('/error?code=404', { replace: true })
                else setError(err.message)
            })
    }, [slug])

    // when we arrive from a chat source link (/topics/x#section-3), scroll to that section
    useEffect(() => {
        if (topic && window.location.hash) {
            document.getElementById(window.location.hash.slice(1))?.scrollIntoView()
        }
    }, [topic])

    if (error) return <main className="dash"><p className="error">{error}</p></main>
    if (!topic) return <p className="status">Loading…</p>

    return (
        <main className="dash reader-page">
            <header>
                <span className="brand dark">PrepNotes</span>
                <div className="actions">
                    {!chatOpen && <button className="btn primary" onClick={() => setChatOpen(true)}>Ask AI</button>}
                    <Link className="btn ghost" to="/dashboard">All topics</Link>
                </div>
            </header>

            <h1>{topic.title}</h1>
            <p className="meta-line">
                {topic.difficulty && <span className="tag">{topic.difficulty}</span>}
                {topic.tags.map((t) => <span className="tag" key={t}>{t}</span>)}
            </p>

            <div className={`topic-layout ${chatOpen ? 'with-chat' : ''}`}>
                <div className="reader">
                    <nav className="toc" aria-label="On this page">
                        <p>On this page</p>
                        <ul>
                            {topic.sections.map((s) => (
                                <li key={s.order} className={`lvl-${s.level}`}>
                                    <a href={`#section-${s.order}`}>{s.heading}</a>
                                </li>
                            ))}
                        </ul>
                    </nav>

                    <article className="prose">
                        {topic.sections.map((s) => {
                            const Heading = s.level === 3 ? 'h3' : 'h2'
                            return (
                                <section key={s.order} id={`section-${s.order}`}>
                                    <Heading>{s.heading}</Heading>
                                    <ReactMarkdown remarkPlugins={[remarkGfm]} components={markdownComponents}>{s.contentMd}</ReactMarkdown>
                                </section>
                            )
                        })}
                    </article>
                </div>

                <ChatPanel topic={topic} open={chatOpen} onClose={() => setChatOpen(false)} />
            </div>
        </main>
    )
}