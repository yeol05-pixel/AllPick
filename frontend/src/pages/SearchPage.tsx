import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Search, PlayCircle, Sparkles, Trophy, Wallet } from 'lucide-react'
import ThemeToggle from '../components/ThemeToggle'

export default function SearchPage() {
  const [input, setInput] = useState('')
  const navigate = useNavigate()

  function onSubmit(e: FormEvent) {
    e.preventDefault()
    const q = input.trim()
    if (!q) return
    navigate(`/results?q=${encodeURIComponent(q)}`)
  }

  function fillExample(text: string) {
    setInput(text)
  }

  return (
    <main className="search-page">
      <ThemeToggle className="theme-toggle-floating" />
      <div className="hero">
        <div className="logo">
          <Sparkles size={28} strokeWidth={2.5} />
          <span>AllPick</span>
        </div>
        <h1 className="hero-title">
          유튜브 영상 한 줄로<br />최저가를 찾아드려요
        </h1>
        <p className="hero-sub">
          상품명 또는 유튜브 링크 → 네이버 · 쿠팡 · 알리 · 당근 · 번개 한 번에 비교
        </p>

        <form onSubmit={onSubmit} className="search-form">
          <Search className="search-icon" size={20} strokeWidth={2.5} />
          <input
            type="text"
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="예: 소니 WH-1000XM5 또는 https://youtu.be/..."
            autoFocus
          />
          <button type="submit">검색</button>
        </form>

        <div className="examples">
          <span className="examples-label">예시</span>
          <button type="button" className="chip" onClick={() => fillExample('아이폰15 케이스')}>
            아이폰15 케이스
          </button>
          <button type="button" className="chip" onClick={() => fillExample('갤럭시 S24 울트라')}>
            갤럭시 S24 울트라
          </button>
          <button
            type="button"
            className="chip chip-youtube"
            onClick={() => fillExample('https://www.youtube.com/watch?v=OSTphlYCbhs')}
          >
            <PlayCircle size={14} /> 유튜브 영상으로
          </button>
        </div>

        <div className="cta-row">
          <Link to="/tournament" className="tournament-cta">
            <Trophy size={18} />
            <span>제품 이상형 월드컵</span>
          </Link>
          <Link to="/cheaper" className="tournament-cta cheaper-cta">
            <Wallet size={18} />
            <span>더 이상 비싸게 사지 마세요</span>
          </Link>
        </div>
      </div>
    </main>
  )
}
