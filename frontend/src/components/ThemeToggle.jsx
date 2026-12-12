import { useEffect, useState } from 'react'

// The first theme is set by the script in index.html, before the page paints.
export default function ThemeToggle() {
  const [theme, setTheme] = useState(document.documentElement.dataset.theme || 'light')

  useEffect(() => {
    document.documentElement.dataset.theme = theme
  }, [theme])

  function toggle() {
    const next = theme === 'dark' ? 'light' : 'dark'
    setTheme(next)
    try { localStorage.setItem('theme', next) } catch { /* storage blocked */ }
  }

  return (
    <button type="button" className="theme-toggle" onClick={toggle}>
      {theme === 'dark' ? '☀ Light' : '☾ Dark'}
    </button>
  )
}
