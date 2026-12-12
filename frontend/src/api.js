// Thin fetch wrapper. credentials: 'include' sends the HttpOnly JWT cookie.
// Pass `body` for JSON or `form` (FormData) for file uploads.
export async function api(path, { method = 'GET', body, form } = {}) {
  const res = await fetch(`/api${path}`, {
    method,
    credentials: 'include',
    headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body: form ?? (body ? JSON.stringify(body) : undefined),
  })
  const data = res.status === 204 ? null : await res.json().catch(() => null)
  if (!res.ok) {
    throw {
      status: res.status,
      code: data?.code,
      message: data?.message || 'Something went wrong. Try again.',
    }
  }
  return data
}

// Streams POST /api/chat (server-sent events). Calls onEvent for every JSON event.
// Each SSE block looks like:  data:{"type":"token","text":"..."}  followed by a blank line.
export async function streamChat(payload, onEvent, signal) {
  const res = await fetch('/api/chat', {
    method: 'POST',
    credentials: 'include',
    signal,
    // JSON is listed too so that errors (401, 429, 400) come back as readable JSON
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream, application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => null)
    throw { status: res.status, code: data?.code, message: data?.message || 'The assistant is not available.' }
  }

  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n')
    let end
    while ((end = buffer.indexOf('\n\n')) >= 0) {
      const block = buffer.slice(0, end)
      buffer = buffer.slice(end + 2)
      const data = block.split('\n').filter((l) => l.startsWith('data:')).map((l) => l.slice(5)).join('\n')
      if (data) onEvent(JSON.parse(data))
    }
  }
}
