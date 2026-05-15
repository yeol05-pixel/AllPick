import { useEffect } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { ArrowLeft, Home, RotateCcw, ShoppingBag, Trophy } from 'lucide-react'
import ThemeToggle from '../components/ThemeToggle'
import type { Participant } from '../types'

type ResultState = {
  winner?: Participant
  category?: string
  initialSize?: number
}

export default function TournamentResultPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const { winner, category, initialSize } = (location.state as ResultState | null) ?? {}

  useEffect(() => {
    if (!winner) navigate('/tournament', { replace: true })
  }, [winner, navigate])

  if (!winner) return null

  const showEn = winner.en && winner.en !== winner.ko
  const priceCompareUrl = `/results?q=${encodeURIComponent(winner.ko)}`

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
            <span>월드컵 결과</span>
          </div>
          <ThemeToggle />
        </div>
      </header>

      <main className="tournament-result">
        <div className="winner-card">
          <div className="winner-crown">
            <Trophy size={48} />
          </div>
          <p className="winner-label">우승</p>
          {category && (
            <p className="winner-context muted">{category} {initialSize}강 월드컵</p>
          )}
          {winner.image ? (
            <img src={winner.image} alt="" className="winner-thumb" />
          ) : (
            <div className="winner-thumb winner-thumb-placeholder">
              <ShoppingBag size={64} />
            </div>
          )}
          <h2 className="winner-name">{winner.ko}</h2>
          {showEn && <p className="winner-en muted">{winner.en}</p>}

          <div className="winner-actions">
            <Link to={priceCompareUrl} className="primary-btn">
              <ShoppingBag size={18} /> 가격 비교 보기
            </Link>
            <Link to="/tournament" className="secondary-btn">
              <RotateCcw size={16} /> 다른 월드컵
            </Link>
          </div>
        </div>
      </main>
    </>
  )
}
