import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ArrowLeft, Home, Loader2, Trophy } from 'lucide-react'
import ThemeToggle from '../components/ThemeToggle'
import { buildTournament } from '../api'

const SIZES = [8, 16] as const

export default function TournamentEntryPage() {
  const navigate = useNavigate()
  const [category, setCategory] = useState('')
  const [size, setSize] = useState<8 | 16>(16)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    const c = category.trim()
    if (!c || loading) return
    setLoading(true)
    setError(null)
    try {
      const build = await buildTournament(c, size)
      navigate('/tournament/play', { state: { build } })
    } catch (e) {
      setError(e instanceof Error ? e.message : '토너먼트 생성 실패')
    } finally {
      setLoading(false)
    }
  }

  return (
    <>
      <header className="top-bar">
        <div className="top-bar-inner">
          <div className="top-bar-actions">
            <button
              type="button"
              className="icon-btn"
              onClick={() => navigate(-1)}
              title="뒤로가기"
              aria-label="뒤로가기"
            >
              <ArrowLeft size={18} />
            </button>
            <Link to="/" className="icon-btn" title="홈으로" aria-label="홈으로">
              <Home size={18} />
            </Link>
          </div>
          <div className="top-bar-title">
            <Trophy size={16} />
            <span>제품 이상형 월드컵</span>
          </div>
          <ThemeToggle />
        </div>
      </header>

      <main className="tournament-entry">
        <h1 className="entry-title">
          어떤 카테고리로<br />월드컵을 시작할까요?
        </h1>
        <p className="entry-sub">유튜브 추천 영상에서 제품을 모아 토너먼트를 만들어드려요</p>

        <form onSubmit={onSubmit} className="entry-form">
          <input
            type="text"
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            placeholder="예: 무선이어폰, 캠핑의자, 게이밍 키보드"
            autoFocus
            disabled={loading}
          />

          <div className="size-selector">
            <p className="size-label">토너먼트 경기수</p>
            <div className="size-options">
              {SIZES.map((n) => (
                <button
                  key={n}
                  type="button"
                  className={`size-chip ${size === n ? 'active' : ''}`}
                  onClick={() => setSize(n)}
                  disabled={loading}
                >
                  {n}강
                </button>
              ))}
            </div>
          </div>

          <button type="submit" className="entry-submit" disabled={loading || !category.trim()}>
            {loading ? (
              <>
                <Loader2 size={18} className="spinner-icon-sm" />
                영상 분석 중... (15~30초)
              </>
            ) : (
              <>
                <Trophy size={18} /> 월드컵 시작
              </>
            )}
          </button>

          {error && <p className="error small">{error}</p>}
        </form>

        <div className="examples">
          <span className="examples-label">예시</span>
          {['무선이어폰', '캠핑의자', '게이밍 키보드', '전기면도기'].map((ex) => (
            <button
              key={ex}
              type="button"
              className="chip"
              onClick={() => setCategory(ex)}
              disabled={loading}
            >
              {ex}
            </button>
          ))}
        </div>
      </main>
    </>
  )
}
