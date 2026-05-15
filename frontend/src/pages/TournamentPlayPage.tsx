import { useEffect, useMemo, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { ArrowLeft, ExternalLink, Home, ShoppingBag, Trophy } from 'lucide-react'
import ThemeToggle from '../components/ThemeToggle'
import type { Participant, TournamentBuild } from '../types'

type State = {
  remaining: Participant[]   // 현재 라운드의 남은 출전자 (앞 2개씩 대결)
  winners: Participant[]     // 다음 라운드 진출자 누적
}

function roundName(size: number): string {
  if (size === 2) return '결승'
  return `${size}강`
}

function roundSteps(initial: number): number[] {
  // 16 → [16, 8, 4, 2], 32 → [32, 16, 8, 4, 2], ...
  const out: number[] = []
  let n = initial
  while (n >= 2) {
    out.push(n)
    n /= 2
  }
  return out
}

export default function TournamentPlayPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const build = (location.state as { build?: TournamentBuild } | null)?.build

  // build 없으면 입력 페이지로 돌려보냄
  useEffect(() => {
    if (!build) navigate('/tournament', { replace: true })
  }, [build, navigate])

  const initial: State | null = useMemo(() => {
    if (!build) return null
    return { remaining: [...build.participants], winners: [] }
  }, [build])

  const [state, setState] = useState<State | null>(initial)

  useEffect(() => {
    setState(initial)
  }, [initial])

  if (!build || !state) return null
  if (state.remaining.length < 2) return null // 잠시 보호 (pick 시점에 처리됨)

  const [a, b] = state.remaining
  // 한 라운드 동안 totalMatches는 고정 (16강 → 항상 8, 4강 → 항상 2)
  const totalMatches = state.remaining.length / 2 + state.winners.length
  const currentRoundSize = totalMatches * 2

  function pick(winner: Participant) {
    if (!state) return
    const nextRemaining = state.remaining.slice(2)
    const nextWinners = [...state.winners, winner]

    if (nextRemaining.length === 0) {
      // 현재 라운드 종료
      if (nextWinners.length === 1) {
        navigate('/tournament/result', {
          replace: true,
          state: { winner: nextWinners[0], category: build!.category, initialSize: build!.size },
        })
        return
      }
      // 다음 라운드로 승격
      setState({ remaining: nextWinners, winners: [] })
      return
    }
    setState({ remaining: nextRemaining, winners: nextWinners })
  }

  const matchNumber = state.winners.length + 1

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

      <main className="tournament-play">
        <h2 className="round-title">{build.category} - {roundName(currentRoundSize)}</h2>
        <RoundProgress initialSize={build.size} currentSize={currentRoundSize} />

        <div className="match-meta">
          <span className="muted small">매치 {matchNumber} / {totalMatches}</span>
        </div>
        <p className="match-hint muted small">마음에 드는 제품을 골라주세요</p>

        <div className="vs-grid">
          <Slot participant={a} onPick={() => pick(a)} />
          <div className="vs-divider">VS</div>
          <Slot participant={b} onPick={() => pick(b)} />
        </div>
      </main>
    </>
  )
}

function RoundProgress({ initialSize, currentSize }: { initialSize: number; currentSize: number }) {
  const steps = roundSteps(initialSize)
  return (
    <div className="round-progress">
      {steps.map((s, i) => {
        const isCurrent = s === currentSize
        const isDone = s > currentSize
        const cls = isCurrent ? 'current' : isDone ? 'done' : 'upcoming'
        return (
          <span key={s} className="round-progress-item">
            <span className={`round-step ${cls}`}>{roundName(s)}</span>
            {i < steps.length - 1 && <span className="round-progress-sep">→</span>}
          </span>
        )
      })}
    </div>
  )
}

function Slot({ participant, onPick }: { participant: Participant; onPick: () => void }) {
  const showEn = participant.en && participant.en !== participant.ko
  const detailUrl = `https://search.shopping.naver.com/search/all?query=${encodeURIComponent(participant.ko)}`
  return (
    <div className="vs-slot">
      <button type="button" className="vs-card" onClick={onPick}>
        {participant.image ? (
          <img src={participant.image} alt="" className="vs-thumb" />
        ) : (
          <div className="vs-thumb vs-thumb-placeholder">
            <ShoppingBag size={36} />
          </div>
        )}
        <div className="vs-info">
          <p className="vs-name-ko">{participant.ko}</p>
          {showEn && <p className="vs-name-en muted small">{participant.en}</p>}
        </div>
      </button>
      <a
        href={detailUrl}
        target="_blank"
        rel="noreferrer"
        className="vs-detail-link"
      >
        <ExternalLink size={12} /> 네이버 쇼핑 인기순
      </a>
    </div>
  )
}
